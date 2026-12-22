package com.ftn.sbnz.service;

import com.ftn.sbnz.model.FinancialSummary;
import com.ftn.sbnz.model.Transaction;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * In-memory skladiste transakcija koje se pri pokretanju aplikacije automatski
 * puni pocetnim skupom od 10 transakcija (svih 9 tipova i svih 7 kategorija)
 * i provlaci ih kroz Drools pravila kako bi sistem odmah imao izvedene zakljucke.
 */
@Service
public class TransactionStoreService {

    private static final long HOUR_MS = 60L * 60L * 1000L;

    private final TransactionProcessor transactionProcessor;
    private final List<Transaction> history = new ArrayList<>();

    public TransactionStoreService(TransactionProcessor transactionProcessor) {
        this.transactionProcessor = transactionProcessor;
    }

    @PostConstruct
    public synchronized void init() {
        resetToSeed();
    }

    public synchronized ProcessingResponse getCurrentState() {
        List<Transaction> workingCopy = cloneInputs(history);
        FinancialSummary summary = transactionProcessor.process(workingCopy);
        return new ProcessingResponse(summary, workingCopy);
    }

    public synchronized ProcessingResponse addAndProcess(Transaction incoming) {
        if (incoming.getId() == null || incoming.getId().isBlank()) {
            incoming.setId(UUID.randomUUID().toString());
        }
        history.add(copyInput(incoming));
        return getCurrentState();
    }

    public synchronized ProcessingResponse resetToSeed() {
        history.clear();
        history.add(tx("prodaja", "250000", hoursAgo(30), "bankovni_transfer", true, "Prodaja IT usluga klijentu Alfa d.o.o."));
        history.add(tx("prodaja", "85000", hoursAgo(20), "kartica", true, "Maloprodaja opreme - kartično plaćanje"));
        history.add(tx("kupovina", "200000", hoursAgo(6), "gotovina", false, "Kupovina kancelarijskog materijala"));
        history.add(tx("plata", "95000", hoursAgo(18), "bankovni_transfer", true, "Isplata mesečne zarade zaposlenom"));
        history.add(tx("kredit", "150000", hoursAgo(48), "bankovni_transfer", true, "Odobreni kratkoročni kredit banke"));
        history.add(tx("otplata_kredita", "30000", hoursAgo(12), "bankovni_transfer", true, "Mesečna rata otplate kredita"));
        history.add(tx("porez", "42000", hoursAgo(10), "bankovni_transfer", true, "Uplata poreza na dobit"));
        history.add(tx("donacija", "15000", hoursAgo(8), "bankovni_transfer", false, "Donacija humanitarnoj organizaciji"));
        history.add(tx("pozajmica", "25000", hoursAgo(5), "bankovni_transfer", false, "Pozajmica partnerskoj firmi"));
        history.add(tx("povracaj", "12000", hoursAgo(4), "kartica", true, "Povraćaj sredstava kupcu po reklamaciji"));
        return getCurrentState();
    }

    public synchronized ProcessingResponse clearAll() {
        history.clear();
        return getCurrentState();
    }

    private Transaction tx(String type, String amount, Date date, String paymentMethod, boolean pdv, String description) {
        Transaction t = new Transaction();
        t.setId(UUID.randomUUID().toString());
        t.setType(type);
        t.setAmount(new BigDecimal(amount));
        t.setDate(date);
        t.setPaymentMethod(paymentMethod);
        t.setPdv(pdv);
        t.setDescription(description);
        return t;
    }

    private Date hoursAgo(int hours) {
        return new Date(System.currentTimeMillis() - hours * HOUR_MS);
    }

    private List<Transaction> cloneInputs(List<Transaction> source) {
        List<Transaction> copy = new ArrayList<>(source.size());
        for (Transaction t : source) {
            copy.add(copyInput(t));
        }
        return copy;
    }

    private Transaction copyInput(Transaction src) {
        Transaction t = new Transaction();
        t.setId(src.getId());
        t.setType(src.getType());
        t.setAmount(src.getAmount());
        t.setDate(src.getDate());
        t.setPaymentMethod(src.getPaymentMethod());
        t.setDescription(src.getDescription());
        t.setPdv(src.isPdv());
        t.setCategory(src.getCategory());
        return t;
    }
}
