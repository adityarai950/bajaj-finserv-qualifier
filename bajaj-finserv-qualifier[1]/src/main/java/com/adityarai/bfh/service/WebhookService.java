package com.adityarai.bfh.service;

import com.adityarai.bfh.model.FinalQueryRequest;
import com.adityarai.bfh.model.GenerateWebhookRequest;
import com.adityarai.bfh.model.WebhookResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class WebhookService {

    private final RestTemplate restTemplate;

    @Value("${api.generateWebhook}")
    private String generateWebhookUrl;

    @Value("${app.name}")
    private String name;

    @Value("${app.regNo}")
    private String regNo;

    @Value("${app.email}")
    private String email;

    public WebhookService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public void runFlow() {
        try {
            GenerateWebhookRequest req = new GenerateWebhookRequest(name, regNo, email);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<GenerateWebhookRequest> entity = new HttpEntity<>(req, headers);

            ResponseEntity<WebhookResponse> response = restTemplate.postForEntity(generateWebhookUrl, entity, WebhookResponse.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                System.err.println("generateWebhook failed: status " + response.getStatusCodeValue());
                return;
            }

            WebhookResponse body = response.getBody();
            if (body == null || body.getWebhook() == null || body.getAccessToken() == null) {
                System.err.println("Missing webhook or accessToken in response");
                return;
            }

            String webhookUrl = body.getWebhook();
            String accessToken = body.getAccessToken();
            System.out.println("Received webhook: " + webhookUrl);
            System.out.println("Received accessToken: " + (accessToken.length() > 10 ? accessToken.substring(0,10) + "..." : accessToken));

            String finalQuery = getFinalQueryForRegNo(regNo);

            submitFinalQuery(webhookUrl, accessToken, finalQuery);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private String getFinalQueryForRegNo(String regNo) {
        int lastTwo = extractLastTwoDigits(regNo);
        boolean odd = (lastTwo % 2) == 1;
        String finalQuery;

        if (odd) {
            finalQuery = "SELECT p.AMOUNT AS SALARY, " +
                         "CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS NAME, " +
                         "TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS AGE, " +
                         "d.DEPARTMENT_NAME " +
                         "FROM PAYMENTS p " +
                         "JOIN EMPLOYEE e ON p.EMP_ID = e.EMP_ID " +
                         "JOIN DEPARTMENT d ON e.DEPARTMENT = d.DEPARTMENT_ID " +
                         "WHERE DAY(p.PAYMENT_TIME) <> 1 " +
                         "ORDER BY p.AMOUNT DESC " +
                         "LIMIT 1;";
        } else {
            finalQuery = "SELECT * FROM table_name;"; // placeholder for Question 2
        }

        return finalQuery;
    }

    private int extractLastTwoDigits(String regNo) {
        if (regNo == null) return 0;
        String digits = regNo.replaceAll("\D+", "");
        if (digits.length() == 0) return 0;
        String lastTwo = digits.length() == 1 ? "0" + digits : digits.substring(digits.length() - 2);
        try {
            return Integer.parseInt(lastTwo);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void submitFinalQuery(String webhookUrl, String accessToken, String finalQuery) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", accessToken);

        FinalQueryRequest body = new FinalQueryRequest(finalQuery);
        HttpEntity<FinalQueryRequest> entity = new HttpEntity<>(body, headers);

        System.out.println("Posting finalQuery to webhook...");
        ResponseEntity<String> resp = restTemplate.postForEntity(webhookUrl, entity, String.class);
        System.out.println("Webhook response status: " + resp.getStatusCode());
        System.out.println("Webhook response body: " + resp.getBody());
    }
}
