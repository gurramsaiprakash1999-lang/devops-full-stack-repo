package com.paypulse.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.core.sync.RequestBody;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@SpringBootApplication
@RestController
public class DemoApplication {

    private final String awsRegion = System.getenv().getOrDefault("AWS_REGION", "us-east-1");
    private final String dynamoTable = System.getenv().getOrDefault("DYNAMODB_TABLE", "PayPulseTransactions");
    private final String s3Bucket = System.getenv().getOrDefault("S3_BUCKET", "paypulse-audit-bucket");

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    @GetMapping("/")
    public String index() {
        String hostname = "Unknown";
        try {
            hostname = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            hostname = "Container Host";
        }

        return "<html><head><style>" +
               "body { background-color: #0b132b; color: #ffffff; font-family: sans-serif; text-align: center; padding-top: 40px; }" +
               ".card { background-color: #1c2541; display: inline-block; padding: 30px; border-radius: 12px; border: 1px solid #48cae4; text-align: left; }" +
               "h1 { color: #48cae4; text-align: center; }" +
               ".badge { background: #00b4d8; color: #000; padding: 6px 12px; border-radius: 20px; font-weight: bold; }" +
               ".btn { background: #48cae4; color: #000; padding: 10px 20px; border-none; border-radius: 6px; font-weight: bold; cursor: pointer; text-decoration: none; display: inline-block; margin-top: 15px; }" +
               "</style></head><body>" +
               "<div class='card'>" +
               "<h1>💳 PayPulse AWS Audit Engine</h1>" +
               "<p><span class='badge'>STATUS: LIVE PRODUCTION</span></p>" +
               "<p><strong>Engine Runtime:</strong> Java 25 / Spring Boot 3.4</p>" +
               "<p><strong>Pod Hostname:</strong> " + hostname + "</p>" +
               "<p><strong>AWS Region:</strong> " + awsRegion + "</p>" +
               "<p><strong>AWS DynamoDB Table:</strong> " + dynamoTable + "</p>" +
               "<p><strong>AWS S3 Bucket:</strong> " + s3Bucket + "</p>" +
               "<p><strong>Server Time:</strong> " + LocalDateTime.now() + " UTC</p>" +
               "<form action='/transaction' method='post'><button type='submit' class='btn'>⚡ Process Test Audit Record (DynamoDB + S3)</button></form>" +
               "</div></body></html>";
    }

    @PostMapping("/transaction")
    public String processTransaction() {
        String txId = "TX-" + UUID.randomUUID().toString().substring(0, 8);
        String timestamp = LocalDateTime.now().toString();

        try {
            // 1. Write Record to AWS DynamoDB
            DynamoDbClient dynamoDb = DynamoDbClient.builder().region(Region.of(awsRegion)).build();
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("TransactionId", AttributeValue.builder().s(txId).build());
            item.put("Timestamp", AttributeValue.builder().s(timestamp).build());
            item.put("Amount", AttributeValue.builder().s("$250.00").build());
            item.put("Status", AttributeValue.builder().s("SUCCESSFUL").build());

            dynamoDb.putItem(PutItemRequest.builder()
                    .tableName(dynamoTable)
                    .item(item)
                    .build());

            // 2. Upload Receipt File to AWS S3 Bucket
            S3Client s3 = S3Client.builder().region(Region.of(awsRegion)).build();
            String receiptContent = "PayPulse Audit Receipt\nTX ID: " + txId + "\nTime: " + timestamp + "\nStatus: SUCCESSFUL";
            
            s3.putObject(PutObjectRequest.builder()
                    .bucket(s3Bucket)
                    .key("receipts/" + txId + ".txt")
                    .build(), RequestBody.fromString(receiptContent));

            return "<html><body style='background:#0b132b;color:#48cae4;font-family:sans-serif;text-align:center;padding-top:100px;'>" +
                   "<h2>✅ Transaction Processed Successfully!</h2>" +
                   "<p><strong>DynamoDB Record Inserted:</strong> " + txId + "</p>" +
                   "<p><strong>S3 Audit File Uploaded:</strong> receipts/" + txId + ".txt</p>" +
                   "<p><a href='/' style='color:#fff;'>⬅ Return to Dashboard</a></p>" +
                   "</body></html>";
        } catch (Exception e) {
            return "<html><body style='background:#0b132b;color:#ff4d4d;font-family:sans-serif;text-align:center;padding-top:100px;'>" +
                   "<h2>❌ Processing Error</h2>" +
                   "<p>" + e.getMessage() + "</p>" +
                   "<p><a href='/' style='color:#fff;'>⬅ Return to Dashboard</a></p>" +
                   "</body></html>";
        }
    }
}
