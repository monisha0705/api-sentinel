package com.apisentinel.sentinel.service;

import com.apisentinel.sentinel.dto.EndpointSummary;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class OpenApiParserService {

    public List<EndpointSummary> parse(String specification) {
        if (specification == null || specification.isBlank()) {
            throw new IllegalArgumentException("OpenAPI specification content is required");
        }

        ParseOptions options = new ParseOptions();
        // Do not resolve external references: uploaded specifications are untrusted input.
        // This prevents the parser from making server-side requests to arbitrary URLs.
        options.setResolve(false);

        SwaggerParseResult result =
                new OpenAPIV3Parser().readContents(
                        specification, null, options
                );

        OpenAPI openAPI = result.getOpenAPI();

        if (openAPI == null || openAPI.getPaths() == null) {
            throw new IllegalArgumentException(
                    "Invalid OpenAPI specification: "
                    + result.getMessages()
            );
        }

        List<EndpointSummary> endpoints = new ArrayList<>();

        for (Map.Entry<String, PathItem> pathEntry
                : openAPI.getPaths().entrySet()) {

            String path = pathEntry.getKey();
            PathItem pathItem = pathEntry.getValue();

            Map<PathItem.HttpMethod, Operation> operations =
                    pathItem.readOperationsMap();

            for (Map.Entry<PathItem.HttpMethod, Operation> operationEntry
                    : operations.entrySet()) {

                PathItem.HttpMethod method = operationEntry.getKey();
                Operation operation = operationEntry.getValue();

                // OpenAPI permits parameters to be declared at either the
                // path-item level or the operation level. Operation-level
                // parameters override path-level parameters with the same
                // (name, in) pair, so count the merged effective set.
                Map<String, io.swagger.v3.oas.models.parameters.Parameter> effectiveParameters =
                        new java.util.LinkedHashMap<>();
                if (pathItem.getParameters() != null) {
                    for (var parameter : pathItem.getParameters()) {
                        if (parameter != null) {
                            effectiveParameters.put(
                                    parameter.getIn() + ":" + parameter.getName(), parameter);
                        }
                    }
                }
                if (operation.getParameters() != null) {
                    for (var parameter : operation.getParameters()) {
                        if (parameter != null) {
                            effectiveParameters.put(
                                    parameter.getIn() + ":" + parameter.getName(), parameter);
                        }
                    }
                }
                int parameterCount = effectiveParameters.size();

                boolean requestBodyRequired =
                        operation.getRequestBody() != null
                        && Boolean.TRUE.equals(
                                operation.getRequestBody().getRequired()
                        );

                List<String> tags = operation.getTags() == null
                        ? List.of()
                        : operation.getTags();

                EndpointSummary endpoint = new EndpointSummary(
                        path,
                        method.name(),
                        operation.getOperationId(),
                        operation.getSummary(),
                        tags,
                        parameterCount,
                        requestBodyRequired
                );

                endpoints.add(endpoint);
            }
        }

        return endpoints;
    }
}
