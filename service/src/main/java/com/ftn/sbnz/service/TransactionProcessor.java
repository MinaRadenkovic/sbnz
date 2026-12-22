package com.ftn.sbnz.service;

import com.ftn.sbnz.model.FinancialSummary;
import com.ftn.sbnz.model.Transaction;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.kie.api.runtime.rule.EntryPoint;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TransactionProcessor {

    private final KieContainer kieContainer;

    public TransactionProcessor(KieContainer kieContainer) {
        this.kieContainer = kieContainer;
    }

    public FinancialSummary process(List<Transaction> transactionHistory) {
        KieSession kieSession = null;
        try {
            kieSession = kieContainer.newKieSession("ksession-rules");
            if (kieSession == null) {
                throw new IllegalStateException("KieSession 'ksession-rules' not found. Available kbases: " + kieContainer.getKieBaseNames());
            }

            FinancialSummary summary = new FinancialSummary();
            kieSession.insert(summary);

            // Faza 1: Podsistem 1 (validacija, klasifikacija, prosirena analiza, knjizenje)
            // + Podsistem 2 Nivo 1 i 2 (agregacija po kategorijama, rezultat, finansijsko stanje)
            // Napomena: posto Transaction ima @role(event) i @timestamp(date), Drools pri samom
            // insert() poziva date.getTime() i baca NullPointerException ako je date == null.
            for (Transaction transaction : transactionHistory) {
                if (transaction.getDate() == null) {
                    transaction.setError("nedostaje_datum");
                    transaction.setValid(false);
                    transaction.addWarning("Datum nije unesen");
                    transaction.addExplanation("Osnovna validacija: datum transakcije mora biti unesen.");
                    continue;
                }
                kieSession.insert(transaction);
            }
            kieSession.fireAllRules();

            // Faza 2: Podsistem 2 Nivo 3 (CEP analiza)
            // Ubacujemo vec klasifikovane i validne dogadjaje u TransactionStream tako da
            // entry-point vidi tacne vrednosti za category i largeTransaction.
            EntryPoint stream = kieSession.getEntryPoint("TransactionStream");
            for (Transaction transaction : transactionHistory) {
                if (transaction.getError() == null && transaction.getDate() != null) {
                    stream.insert(transaction);
                }
            }
            kieSession.fireAllRules();

            return summary;
        } finally {
            if (kieSession != null) {
                kieSession.dispose();
            }
        }
    }
}
