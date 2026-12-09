package com.fixforward.lifecycle.client;

import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class HttpQuotationClient implements QuotationClient {

    private static final ParameterizedTypeReference<List<QuotationSnapshot>> QUOTATIONS =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public HttpQuotationClient(
            RestClient.Builder builder,
            @Value("${QUOTATION_SERVICE_BASE_URL:http://localhost:8085}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    @Override
    public List<QuotationSnapshot> findForRepairRequest(
            UUID repairRequestId, String authorizationHeader) {
        try {
            List<QuotationSnapshot> quotations = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/quotations")
                            .queryParam("repairRequestId", repairRequestId)
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(QUOTATIONS);
            if (quotations == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Quotation Service returned an empty response.");
            }
            return quotations;
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Repair request not found.", exception);
            }
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                throw new ResponseStatusException(HttpStatus.valueOf(status),
                        "Quotation access could not be verified.", exception);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Quotation Service could not return repair quotations.", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Quotation Service is unavailable.", exception);
        }
    }
}
