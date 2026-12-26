package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.service.SecurityGraphService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

@Service
public class GenerationExperimentService {
    private final TestGenerationStrategyService generationService;
    private final GenerationExperimentRepository repository;
    private final ObjectMapper mapper;

    public GenerationExperimentService(TestGenerationStrategyService generationService,
                                       GenerationExperimentRepository repository,
                                       ObjectMapper mapper) {
        this.generationService=generationService; this.repository=repository; this.mapper=mapper;
    }

    @Transactional
    public GenerationExperimentResult run(GenerationExperimentRequest request) {
        if (request == null || request.definition() == null || request.strategies() == null
                || request.strategies().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Experiment name, graph definition, and strategies are required");
        }
        int repetitions = request.repetitions() == null ? 5 : request.repetitions();
        if (repetitions < 1 || repetitions > 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Repetitions must be between 1 and 30");
        }
        String name = request.name() == null || request.name().isBlank()
                ? "Generation experiment" : request.name().trim();
        if (name.length() > 160) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Experiment name must be at most 160 characters");
        }
        long seed = request.randomSeed() == null ? new Random().nextLong() : request.randomSeed();
        List<String> strategies = request.strategies().stream()
                .map(value -> value == null ? "" : value.trim().toUpperCase(Locale.ROOT)).toList();
        if (new HashSet<>(strategies).size() != strategies.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate strategies are not allowed");
        }

        Random random = new Random(seed);
        List<GenerationExperimentResult.TrialResult> trials = new ArrayList<>();
        Map<String, List<Double>> times = new LinkedHashMap<>();
        Map<String, List<Integer>> counts = new LinkedHashMap<>();
        strategies.forEach(strategy -> { times.put(strategy, new ArrayList<>()); counts.put(strategy, new ArrayList<>()); });

        int order = 0;
        for (int repetition = 1; repetition <= repetitions; repetition++) {
            List<String> shuffled = new ArrayList<>(strategies);
            Collections.shuffle(shuffled, random);
            for (String strategy : shuffled) {
                long trialStarted = System.nanoTime();
                StrategyGenerationResult generated = generationService.generate(
                        new TestGenerationStrategyRequest(request.definition(), List.of(strategy))).getFirst();
                double elapsedMillis = (System.nanoTime() - trialStarted) / 1_000_000.0;
                times.get(strategy).add(elapsedMillis);
                counts.get(strategy).add(generated.generatedTestCount());
                trials.add(new GenerationExperimentResult.TrialResult(repetition, ++order, strategy,
                        generated.generatedTestCount(), elapsedMillis));
            }
        }

        Map<String, GenerationExperimentResult.StrategyStatistics> statistics = new LinkedHashMap<>();
        for (String strategy : strategies) {
            List<Double> measurements = times.get(strategy);
            double mean = measurements.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double variance = measurements.stream().mapToDouble(value -> (value - mean) * (value - mean))
                    .average().orElse(0);
            int total = counts.get(strategy).stream().mapToInt(Integer::intValue).sum();
            double meanCount = counts.get(strategy).stream().mapToInt(Integer::intValue).average().orElse(0);
            statistics.put(strategy, new GenerationExperimentResult.StrategyStatistics(total, meanCount,
                    mean, Math.sqrt(variance), measurements.stream().mapToDouble(Double::doubleValue).min().orElse(0),
                    measurements.stream().mapToDouble(Double::doubleValue).max().orElse(0)));
        }
        Instant now = Instant.now();
        GenerationExperimentResult result = new GenerationExperimentResult(null, name, repetitions,
                seed, now, statistics, List.copyOf(trials));
        try {
            String definition = mapper.writeValueAsString(request);
            String resultJson = mapper.writeValueAsString(result);
            GenerationExperimentEntity saved = repository.save(new GenerationExperimentEntity(
                    name, repetitions, seed, definition, resultJson, now));
            return new GenerationExperimentResult(saved.getId(), name, repetitions, seed, now,
                    statistics, List.copyOf(trials));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize generation experiment", ex);
        }
    }


    @Transactional(readOnly = true)
    public String exportCsv(UUID id) {
        GenerationExperimentResult result = get(id);
        StringBuilder csv = new StringBuilder(
                "experiment_id,name,seed,repetitions,trial,repetition,execution_order,strategy,generated_test_count,generation_time_ms\n");
        for (GenerationExperimentResult.TrialResult trial : result.trials()) {
            csv.append(csv(result.experimentId().toString())).append(',')
                    .append(csv(result.name())).append(',')
                    .append(result.randomSeed()).append(',')
                    .append(result.repetitions()).append(',')
                    .append(csv(result.experimentId() + "-" + trial.executionOrder())).append(',')
                    .append(trial.repetition()).append(',')
                    .append(trial.executionOrder()).append(',')
                    .append(csv(trial.strategy())).append(',')
                    .append(trial.generatedTestCount()).append(',')
                    .append(String.format(Locale.ROOT, "%.6f", trial.generationTimeMillis()))
                    .append('\n');
        }
        return csv.toString();
    }

    private String csv(String value) {
        String safe = value == null ? "" : value;
        if (!safe.isEmpty() && "=+-@\\t\\r".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        String escaped = safe.replace(String.valueOf('"'), String.valueOf('"') + '"');
        return '"' + escaped + '"';
    }

    @Transactional(readOnly = true)
    public List<GenerationExperimentResult> list() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(entity -> {
            try {
                GenerationExperimentResult result = mapper.readValue(
                        entity.getResultJson(), GenerationExperimentResult.class);
                return new GenerationExperimentResult(entity.getId(), result.name(), result.repetitions(),
                        result.randomSeed(), result.createdAt(), result.strategies(), result.trials());
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("Stored generation experiment is invalid", ex);
            }
        }).toList();
    }

    @Transactional(readOnly = true)
    public GenerationExperimentResult get(UUID id) {
        GenerationExperimentEntity entity = repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
        try {
            GenerationExperimentResult result = mapper.readValue(
                    entity.getResultJson(), GenerationExperimentResult.class);
            return new GenerationExperimentResult(entity.getId(), result.name(), result.repetitions(),
                    result.randomSeed(), result.createdAt(), result.strategies(), result.trials());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored generation experiment is invalid", ex);
        }
    }
}
