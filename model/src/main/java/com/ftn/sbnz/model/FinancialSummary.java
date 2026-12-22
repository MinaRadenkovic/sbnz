package com.ftn.sbnz.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FinancialSummary {

    private BigDecimal totalIncome = BigDecimal.ZERO;
    private BigDecimal totalExpense = BigDecimal.ZERO;
    private String financialState;
    private List<String> warnings = new ArrayList<>();
    private Map<String, BigDecimal> categoryBalances = new HashMap<>();
    private BigDecimal result = BigDecimal.ZERO;

    public BigDecimal getTotalIncome() {
        return totalIncome;
    }

    public void setTotalIncome(BigDecimal totalIncome) {
        if (totalIncome != null) {
            this.totalIncome = totalIncome;
        }
    }

    public BigDecimal getTotalExpense() {
        return totalExpense;
    }

    public void setTotalExpense(BigDecimal totalExpense) {
        if (totalExpense != null) {
            this.totalExpense = totalExpense;
        }
    }

    public String getFinancialState() {
        return financialState;
    }

    public void setFinancialState(String financialState) {
        this.financialState = financialState;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void addWarning(String warning) {
        if (warning != null && !warning.isBlank() && !warnings.contains(warning)) {
            warnings.add(warning);
        }
    }

    public Map<String, BigDecimal> getCategoryBalances() {
        return categoryBalances;
    }

    public void setCategoryBalance(String category, BigDecimal amount) {
        if (category != null && amount != null) {
            categoryBalances.put(category, amount);
        }
    }

    public BigDecimal getResult() {
        return result;
    }

    public void setResult(BigDecimal result) {
        if (result != null) {
            this.result = result;
        }
    }

    @Override
    public String toString() {
        return "FinancialSummary{" +
                "totalIncome=" + totalIncome +
                ", totalExpense=" + totalExpense +
                ", financialState='" + financialState + '\'' +
                ", warnings=" + warnings +
                ", categoryBalances=" + categoryBalances +
                ", result=" + result +
                '}';
    }
}
