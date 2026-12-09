package uga.menik.csx370.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

@Service
public class AIQueryService {

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public String interpretQuery(String query) {

        try {
            String prompt = """
                Extract food and ingredient keywords from
                the user's recipe search.
                Return only space-separated keywords.
                Do not include explanations.
                Do not invent ingredients.

                User request:
                """ + query;

            String body = mapper.writeValueAsString(Map.of(
                "model", "recipe-ai",
                "messages", List.of(
                    Map.of("role", "user", "content", prompt)
                ),
                "temperature", 0.0,
                "max_tokens", 100
            ));

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                    "http://127.0.0.1:8090/v1/chat/completions"))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                return query;
            }

            String keywords = mapper.readTree(response.body())
                .path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asText()
                .trim();

            if (keywords.isBlank()) {
                return query;
            }

            System.out.println("AI keywords: " + keywords);

            return keywords;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return query;

        } catch (Exception e) {
            System.out.println(
                "AI unavailable. Using regular search."
            );
            return query;
        }
    }
}
