package com.apisentinel.sentinel.research;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "generation_experiments")
public class GenerationExperimentEntity {
    @Id @GeneratedValue private UUID id;
    @Column(nullable = false, length = 160) private String name;
    @Column(nullable = false) private int repetitions;
    @Column(name = "random_seed", nullable = false) private long randomSeed;
    @Column(name = "request_definition", nullable = false, columnDefinition = "TEXT")
    private String requestDefinition;
    @Column(name = "result_json", nullable = false, columnDefinition = "TEXT")
    private String resultJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected GenerationExperimentEntity() {}
    public GenerationExperimentEntity(String name, int repetitions, long randomSeed,
                                      String requestDefinition, String resultJson, Instant createdAt) {
        this.name=name; this.repetitions=repetitions; this.randomSeed=randomSeed;
        this.requestDefinition=requestDefinition; this.resultJson=resultJson; this.createdAt=createdAt;
    }
    public UUID getId(){return id;}
    public String getName(){return name;}
    public int getRepetitions(){return repetitions;}
    public long getRandomSeed(){return randomSeed;}
    public String getRequestDefinition(){return requestDefinition;}
    public String getResultJson(){return resultJson;}
    public Instant getCreatedAt(){return createdAt;}
}
