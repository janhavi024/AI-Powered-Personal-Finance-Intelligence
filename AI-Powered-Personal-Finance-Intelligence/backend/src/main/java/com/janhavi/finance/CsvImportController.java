package com.janhavi.finance;

import org.apache.commons.csv.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/import")
@CrossOrigin(origins = {"http://localhost:5173","http://127.0.0.1:5173"})
public class CsvImportController {
    private final JdbcTemplate db;
    public CsvImportController(JdbcTemplate db) { this.db = db; }

    @PostMapping(value="/csv", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,Object> importCsv(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.isEmpty() || !Objects.requireNonNullElse(file.getOriginalFilename(),"").toLowerCase().endsWith(".csv"))
            throw new IllegalArgumentException("Please upload a non-empty CSV file.");
        int imported=0, skipped=0;
        List<String> detected = new ArrayList<>();
        try (var reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             var parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true).setTrim(true).build().parse(reader)) {
            Map<String,String> headers = new HashMap<>();
            parser.getHeaderMap().keySet().forEach(h -> headers.put(normalize(h), h));
            String dateCol = first(headers,"date","transactiondate","valuedate","postingdate");
            String descCol = first(headers,"description","narration","details","merchant","transaction","name");
            String amountCol = first(headers,"amount","transactionamount");
            String debitCol = first(headers,"debit","withdrawal","withdrawals");
            String creditCol = first(headers,"credit","deposit","deposits");
            if (descCol==null || (amountCol==null && debitCol==null && creditCol==null))
                throw new IllegalArgumentException("CSV needs a description/narration column and an amount, debit or credit column.");
            detected.add("Description: "+descCol);
            detected.add("Amount: "+Objects.toString(amountCol, debitCol!=null?debitCol:creditCol));
            if(dateCol!=null) detected.add("Date: "+dateCol);

            for (CSVRecord row : parser) {
                try {
                    String title=row.get(descCol);
                    if(title==null || title.isBlank()) { skipped++; continue; }
                    BigDecimal amount;
                    String type;
                    if(amountCol!=null) {
                        String raw=row.get(amountCol).replaceAll("[₹,$, ]","");
                        if(raw.startsWith("(") && raw.endsWith(")")) raw="-"+raw.substring(1,raw.length()-1);
                        amount=new BigDecimal(raw);
                        String typeCol=first(headers,"type","transactiontype","drcr");
                        String t=typeCol==null?"":row.get(typeCol).toLowerCase(Locale.ROOT);
                        type=(t.contains("credit") || t.equals("cr") || amount.signum()>0)?"INCOME":"EXPENSE";
                        amount=amount.abs();
                    } else {
                        String debit=debitCol==null?"":row.get(debitCol).replaceAll("[₹,$, ]","");
                        String credit=creditCol==null?"":row.get(creditCol).replaceAll("[₹,$, ]","");
                        boolean hasCredit=!credit.isBlank() && new BigDecimal(credit).signum()!=0;
                        String raw=hasCredit?credit:debit;
                        amount=new BigDecimal(raw);
                        type=hasCredit?"INCOME":"EXPENSE";
                    }
                    if(amount.signum()<=0) { skipped++; continue; }
                    LocalDate date=dateCol==null?LocalDate.now():parseDate(row.get(dateCol));
                    String category=classify(title,type);
                    Long categoryId=db.queryForObject("SELECT id FROM categories WHERE name=? AND kind=?",Long.class,category,type);
                    if(categoryId==null) { skipped++; continue; }
                    Integer duplicate=db.queryForObject("SELECT COUNT(*) FROM transactions WHERE title=? AND amount=? AND transaction_date=?",Integer.class,title,amount,date);
                    if(duplicate!=null && duplicate>0) { skipped++; continue; }
                    db.update("INSERT INTO transactions(title,amount,type,category_id,transaction_date,notes) VALUES(?,?,?,?,?,?)",
                        title,amount,type,categoryId,date,"Imported from CSV · auto-categorised");
                    imported++;
                } catch(Exception rowError) { skipped++; }
            }
        }
        return Map.of("imported",imported,"skipped",skipped,"detectedColumns",detected,
            "message","CSV processed. Categories were assigned using editable keyword-based rules.");
    }

    private String classify(String text,String type) {
        if(type.equals("INCOME")) {
            String s=text.toLowerCase(Locale.ROOT);
            return s.contains("salary") || s.contains("payroll") ? "Salary" : "Freelance";
        }
        String s=text.toLowerCase(Locale.ROOT);
        if(has(s,"uber","ola","fuel","petrol","metro","bus","rapido")) return "Transport";
        if(has(s,"swiggy","zomato","restaurant","cafe","grocery","groceries","food")) return "Food";
        if(has(s,"amazon","flipkart","mall","shopping","myntra")) return "Shopping";
        if(has(s,"electricity","water bill","recharge","internet","broadband","rent")) return "Bills";
        if(has(s,"hospital","pharmacy","medical","doctor","clinic")) return "Health";
        if(has(s,"course","udemy","college","books","education")) return "Education";
        if(has(s,"movie","netflix","spotify","game","cinema")) return "Entertainment";
        return "Other";
    }
    private boolean has(String s,String... words) { for(String w:words) if(s.contains(w)) return true; return false; }
    private String normalize(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z]",""); }
    private String first(Map<String,String> h,String... keys) { for(String k:keys) if(h.containsKey(k)) return h.get(k); return null; }
    private LocalDate parseDate(String s) {
        if(s==null || s.isBlank()) return LocalDate.now();
        for(DateTimeFormatter f:List.of(DateTimeFormatter.ISO_LOCAL_DATE,DateTimeFormatter.ofPattern("d/M/yyyy"),DateTimeFormatter.ofPattern("M/d/yyyy"),DateTimeFormatter.ofPattern("d-M-yyyy")))
            try { return LocalDate.parse(s.trim(),f); } catch(Exception ignored) {}
        throw new IllegalArgumentException("Unsupported date format: "+s);
    }
}
