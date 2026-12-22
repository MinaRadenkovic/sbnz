package com.ftn.sbnz.service;

import com.ftn.sbnz.model.FinancialSummary;
import com.ftn.sbnz.model.Transaction;

import java.util.List;

public record ProcessingResponse(FinancialSummary summary, List<Transaction> transactions) {
}
