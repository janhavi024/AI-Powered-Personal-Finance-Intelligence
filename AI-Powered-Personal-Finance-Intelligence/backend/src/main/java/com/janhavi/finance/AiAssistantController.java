package com.janhavi.finance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import java.util.*;

@RestController
@RequestMapping("/api/assistant")
@CrossOrigin(origins = {"http://localhost:5173","http://127.0.0.1:5173"})
public class AiAssistantController {
    private final JdbcTemplate db;
    private final RestTemplate http = new RestTemplate();
    @Value("${OLLAMA_BASE_URL:http://localhost:11434}") private String ollamaBaseUrl;
    @Value("${OLLAMA_MODEL:olmo2:7b}") private String ollamaModel;
    public AiAssistantController(JdbcTemplate db) { this.db=db; }

    @PostMapping("/chat")
    public Map<String,Object> chat(@RequestBody Map<String,String> request) {
        String question=Objects.requireNonNullElse(request.get("message"),"").trim();
        if(question.isBlank()) throw new IllegalArgumentException("Please enter a question.");
        try {
            List<Map<String,Object>> tx=db.queryForList("SELECT t.title,t.amount,t.type,t.transaction_date,c.name category FROM transactions t JOIN categories c ON c.id=t.category_id ORDER BY t.transaction_date DESC LIMIT 100");
            String context="Recent finance transactions (up to 100): "+tx;
            Map<String,Object> payload=Map.of("model",ollamaModel,"stream",false,"messages",List.of(
                Map.of("role","system","content","You are FinSight, a personal finance assistant. Use only the supplied transaction context. Be clear and cautious. Do not claim to be a financial adviser or recommend specific securities. State when data is insufficient."),
                Map.of("role","user","content",context+"\n\nQuestion: "+question)
            ));
            HttpHeaders headers=new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map> response=http.postForEntity(ollamaBaseUrl.replaceAll("/$","")+"/api/chat",new HttpEntity<>(payload,headers),Map.class);
            Map body=response.getBody(); Map message=body==null?Map.of():(Map)body.getOrDefault("message",Map.of());
            String answer=String.valueOf(message.getOrDefault("content","Ollama returned an empty response."));
            return Map.of("mode","ollama","model",ollamaModel,"answer",answer);
        } catch(Exception e) {
            return Map.of("mode","unavailable","answer","Could not reach Ollama. Make sure Ollama is running, the model is downloaded (ollama pull "+ollamaModel+") and OLLAMA_BASE_URL is correct.");
        }
    }
}
