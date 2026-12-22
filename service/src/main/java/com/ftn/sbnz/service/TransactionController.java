package com.ftn.sbnz.service;

import com.ftn.sbnz.model.FinancialSummary;
import com.ftn.sbnz.model.Transaction;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class TransactionController {

    private final TransactionProcessor transactionProcessor;
    private final TransactionStoreService transactionStoreService;

    public TransactionController(TransactionProcessor transactionProcessor, TransactionStoreService transactionStoreService) {
        this.transactionProcessor = transactionProcessor;
        this.transactionStoreService = transactionStoreService;
    }

    @PostMapping(value = "/process", produces = "application/json;charset=UTF-8")
    public ProcessingResponse process(@RequestBody List<Transaction> transactions) {
        FinancialSummary summary = transactionProcessor.process(transactions);
        return new ProcessingResponse(summary, transactions);
    }

    @GetMapping(value = "/state", produces = "application/json;charset=UTF-8")
    public ProcessingResponse getState() {
        return transactionStoreService.getCurrentState();
    }

    @PostMapping(value = "/transactions", produces = "application/json;charset=UTF-8")
    public ProcessingResponse addTransaction(@RequestBody Transaction transaction) {
        return transactionStoreService.addAndProcess(transaction);
    }

    @PostMapping(value = "/transactions/reset", produces = "application/json;charset=UTF-8")
    public ProcessingResponse resetToSeed() {
        return transactionStoreService.resetToSeed();
    }

    @DeleteMapping(value = "/transactions", produces = "application/json;charset=UTF-8")
    public ProcessingResponse clearAll() {
        return transactionStoreService.clearAll();
    }
}
