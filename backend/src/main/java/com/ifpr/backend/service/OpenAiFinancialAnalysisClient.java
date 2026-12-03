package com.ifpr.backend.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.databind.JsonNode;
import com.ifpr.backend.dto.WalletSummaryResponseDTO;

@Service
public class OpenAiFinancialAnalysisClient {

    private static final String API_URL = "https://api.openai.com/v1/responses";

    private static final String INSTRUCTIONS = """
            Você é um assistente de educação financeira.

            Analise os dados financeiros agregados fornecidos.

            Responda em português brasileiro, de forma clara
            e objetiva.

            Apresente:
            1. Uma avaliação da situação financeira.
            2. Um ponto positivo, quando houver.
            3. Um possível ponto de atenção.
            4. Uma recomendação prática de organização financeira.

            Utilize somente os valores fornecidos.
            Não invente transações, categorias ou períodos.
            Não recomende investimentos ou produtos financeiros.
            Não trate a análise como aconselhamento profissional.
            """;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public OpenAiFinancialAnalysisClient(
            RestClient.Builder restClientBuilder,
            @Value("${OPENAI_API_KEY:}") String apiKey,
            @Value("${OPENAI_MODEL:gpt-5.4-mini}") String model) {

        this.restClient = restClientBuilder.build();
        this.apiKey = apiKey;
        this.model = model;
    }

    public String analyze(WalletSummaryResponseDTO summary) {

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("A integração com IA não está configurada");
        }

        String financialData = """
                Dados financeiros da carteira, em reais:

                Total de receitas: %s
                Total de despesas: %s
                Saldo: %s

                Analise exclusivamente esses valores.
                """.formatted(
                summary.totalIncome().toPlainString(),
                summary.totalExpense().toPlainString(),
                summary.balance().toPlainString()
        );

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "instructions", INSTRUCTIONS,
                "input", financialData,
                "store", false,
                "max_output_tokens", 600
        );

        JsonNode response;

        try {
            response = restClient.post()
                    .uri(API_URL)
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + apiKey
                    )
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);

        } catch (RestClientException exception) {
            throw new IllegalStateException(
                    "Não foi possível consultar o serviço de IA",
                    exception
            );
        }

        return extractAnalysis(response);
    }

    private String extractAnalysis(JsonNode response) {

        if (response == null || !"completed".equals(response.path("status").asText())) {

            throw new IllegalStateException("A API de IA não concluiu a análise");
        }

        StringBuilder analysis = new StringBuilder();

        for (JsonNode output : response.path("output")) {

            if (!"message".equals(output.path("type").asText())) {
                continue;
            }

            for (JsonNode content : output.path("content")) {

                if (!"output_text".equals(content.path("type").asText())) {
                    continue;
                }

                String text = content.path("text").asText();

                if (!text.isBlank()) {

                    if (analysis.length() > 0) {
                        analysis.append("\n");
                    }

                    analysis.append(text);
                }
            }
        }

        if (analysis.isEmpty()) {
            throw new IllegalStateException("A API de IA retornou uma análise vazia");
        }

        return analysis.toString().trim();
    }
}
