package com.janhavi.finance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = {"http://localhost:5173","http://127.0.0.1:5173"})
public class ApiController {
  private final JdbcTemplate db;
  private final RestTemplate http = new RestTemplate();
  @Value("${OLLAMA_BASE_URL:http://localhost:11434}") private String ollamaBaseUrl;
  @Value("${OLLAMA_MODEL:olmo2:7b}") private String ollamaModel;

  public ApiController(JdbcTemplate db) { this.db = db; }

  public record Tx(@NotBlank String title, @NotNull @DecimalMin("0.01") BigDecimal amount,
    @NotBlank String type, @NotNull Long categoryId, @NotNull LocalDate transactionDate, String notes) {}
  public record Budget(@NotNull Long categoryId, @NotNull LocalDate month,
    @NotNull @DecimalMin("0.01") BigDecimal limitAmount) {}

  @GetMapping("/categories")
  public List<Map<String,Object>> categories() {
    return db.queryForList("SELECT id,name,kind FROM categories ORDER BY kind,name");
  }

  @GetMapping("/transactions")
  public List<Map<String,Object>> transactions() {
    return db.queryForList("SELECT t.id,t.title,t.amount,t.type,t.category_id AS \"categoryId\",c.name AS category,t.transaction_date AS \"transactionDate\",t.notes FROM transactions t JOIN categories c ON c.id=t.category_id ORDER BY t.transaction_date DESC,t.id DESC");
  }

  @PostMapping("/transactions")
  public Map<String,Object> create(@Valid @RequestBody Tx t) {
    db.update("INSERT INTO transactions(title,amount,type,category_id,transaction_date,notes) VALUES(?,?,?,?,?,?)",
      t.title(),t.amount(),type(t.type()),t.categoryId(),t.transactionDate(),t.notes());
    return Map.of("created",true);
  }

  @DeleteMapping("/transactions/{id}")
  public Map<String,Object> delete(@PathVariable long id) {
    db.update("DELETE FROM transactions WHERE id=?",id); return Map.of("deleted",true);
  }

  @GetMapping("/dashboard")
  public Map<String,Object> dashboard(@RequestParam(required=false) String month) {
    YearMonth ym = month == null ? YearMonth.now() : YearMonth.parse(month);
    LocalDate start=ym.atDay(1), end=ym.plusMonths(1).atDay(1);
    Map<String,Object> sums=db.queryForMap("SELECT COALESCE(SUM(CASE WHEN type='INCOME' THEN amount ELSE 0 END),0) income, COALESCE(SUM(CASE WHEN type='EXPENSE' THEN amount ELSE 0 END),0) expenses FROM transactions WHERE transaction_date>=? AND transaction_date<?",start,end);
    BigDecimal income=(BigDecimal)sums.get("income"), expenses=(BigDecimal)sums.get("expenses");
    Map<String,Object> out=new LinkedHashMap<>();
    out.put("month",ym.toString()); out.put("income",income); out.put("expenses",expenses); out.put("balance",income.subtract(expenses));
    out.put("categoryBreakdown",db.queryForList("SELECT c.name category,SUM(t.amount) amount FROM transactions t JOIN categories c ON c.id=t.category_id WHERE t.type='EXPENSE' AND t.transaction_date>=? AND t.transaction_date<? GROUP BY c.name ORDER BY amount DESC",start,end));
    return out;
  }

  @GetMapping("/budgets")
  public List<Map<String,Object>> budgets(@RequestParam(required=false) String month) {
    LocalDate m=(month==null?YearMonth.now():YearMonth.parse(month)).atDay(1);
    return db.queryForList("SELECT b.id,b.category_id AS \"categoryId\",c.name category,b.month,b.limit_amount AS \"limitAmount\",COALESCE(SUM(t.amount),0) spent FROM budgets b JOIN categories c ON c.id=b.category_id LEFT JOIN transactions t ON t.category_id=b.category_id AND t.type='EXPENSE' AND t.transaction_date>=b.month AND t.transaction_date<(b.month + INTERVAL '1 month') WHERE b.month=? GROUP BY b.id,c.name ORDER BY c.name",m);
  }

  @PostMapping("/budgets")
  public Map<String,Object> saveBudget(@Valid @RequestBody Budget b) {
    db.update("INSERT INTO budgets(category_id,month,limit_amount) VALUES(?,?,?) ON CONFLICT(category_id,month) DO UPDATE SET limit_amount=EXCLUDED.limit_amount",b.categoryId(),b.month().withDayOfMonth(1),b.limitAmount());
    return Map.of("saved",true);
  }

  @DeleteMapping("/budgets/{id}")
  public Map<String,Object> deleteBudget(@PathVariable long id) {
    db.update("DELETE FROM budgets WHERE id=?",id); return Map.of("deleted",true);
  }

  @GetMapping("/insights")
  public List<Map<String,Object>> insights() {
    List<Map<String,Object>> rows=db.queryForList("SELECT c.name category,SUM(t.amount) amount FROM transactions t JOIN categories c ON c.id=t.category_id WHERE t.type='EXPENSE' AND date_trunc('month',t.transaction_date)=date_trunc('month',CURRENT_DATE) GROUP BY c.name ORDER BY amount DESC");
    if(rows.isEmpty()) return List.of(Map.of("title","Start with your first transaction","message","Add a few income and expense entries to see your spending patterns."));
    Map<String,Object> top=rows.get(0);
    return List.of(
      Map.of("title","Largest spending category","message","Your highest recorded expense category this month is "+top.get("category")+" ("+top.get("amount")+"). Review the transactions in this category."),
      Map.of("title","Monthly spending snapshot","message","Compare your recorded expenses with your income and planned budgets before making spending decisions.")
    );
  }

  @PostMapping("/insights/ai")
  public Map<String,Object> aiInsights() {
    try {
      String data=transactions().toString();
      Map<String,Object> payload=Map.of("model",ollamaModel,"stream",false,"messages",List.of(
        Map.of("role","system","content","You are a cautious personal budgeting assistant. Give informational observations, not investment advice. Use only the supplied transaction data."),
        Map.of("role","user","content","Summarise these transactions, identify spending patterns and give three practical budgeting observations: "+data)
      ));
      HttpHeaders headers=new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
      ResponseEntity<Map> response=http.postForEntity(ollamaBaseUrl.replaceAll("/$","")+"/api/chat",new HttpEntity<>(payload,headers),Map.class);
      Map body=response.getBody(); Map message=body==null?Map.of():(Map)body.getOrDefault("message",Map.of());
      return Map.of("mode","ai","answer",String.valueOf(message.getOrDefault("content","Ollama returned an empty response.")),"model",ollamaModel);
    } catch(Exception e) {
      return Map.of("mode","rule-based","insights",insights(),"note","Ollama is unavailable. Start Ollama and pull the configured model to enable local AI summaries.");
    }
  }

  private String type(String t) {
    String v=t.toUpperCase(Locale.ROOT);
    if(!v.equals("INCOME")&&!v.equals("EXPENSE")) throw new IllegalArgumentException("Type must be INCOME or EXPENSE");
    return v;
  }
}
