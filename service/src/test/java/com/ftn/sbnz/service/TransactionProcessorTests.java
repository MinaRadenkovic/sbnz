package com.ftn.sbnz.service;

import com.ftn.sbnz.model.FinancialSummary;
import com.ftn.sbnz.model.Transaction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class TransactionProcessorTests {

    private static final long HOUR_MS = 60L * 60L * 1000L;
    private static final long DAY_MS = 24L * HOUR_MS;

    @Autowired
    private TransactionProcessor processor;

    @Autowired
    private TransactionStoreService storeService;

    @Test
    void shouldClassifyPurchaseAndCreateCashBooking() {
        Transaction transaction = transaction("kupovina", "gotovina", "200000", false);

        FinancialSummary summary = processor.process(List.of(transaction));

        assertEquals("rashod", transaction.getCategory());
        assertEquals("troskovi", transaction.getJournalDebit());
        assertEquals("kasa", transaction.getJournalCredit());
        assertTrue(transaction.isValid());
        assertTrue(transaction.isLargeTransaction());
        assertTrue(transaction.isTaxReview());
        assertTrue(transaction.isNeededTaxReview());
        assertTrue(transaction.isPotentialTaxProblem());
        assertTrue(transaction.isNeededAdditionalReview());
        assertFalse(transaction.getExplanations().isEmpty());
        assertEquals(new BigDecimal("200000"), summary.getTotalExpense());
        assertEquals("gubitak", summary.getFinancialState());
    }

    @Test
    void shouldClassifySaleAndCalculateProfit() {
        Transaction purchase = transaction("kupovina", "bankovni_transfer", "100000", true);
        Transaction sale = transaction("prodaja", "bankovni_transfer", "250000", true);

        FinancialSummary summary = processor.process(List.of(purchase, sale));

        assertEquals("prihod", sale.getCategory());
        assertEquals("tekuci_racun", sale.getJournalDebit());
        assertEquals("prihodi", sale.getJournalCredit());
        assertFalse(purchase.isLargeTransaction());
        assertEquals("dobit", summary.getFinancialState());
        assertEquals(new BigDecimal("250000"), summary.getTotalIncome());
        assertEquals(new BigDecimal("100000"), summary.getTotalExpense());
        assertEquals(new BigDecimal("150000"), summary.getResult());
    }

    @Test
    void shouldRejectNegativeAmountWithoutClassifying() {
        Transaction transaction = transaction("kupovina", "gotovina", "-10", true);

        FinancialSummary summary = processor.process(List.of(transaction));

        assertFalse(transaction.isValid());
        assertEquals("nevalidan_unos", transaction.getError());
        assertNull(transaction.getCategory());
        assertNull(transaction.getJournalDebit());
        assertTrue(transaction.getWarnings().contains("Iznos je negativan"));
        assertEquals(BigDecimal.ZERO, summary.getTotalExpense());
    }

    @Test
    void shouldRejectFutureDate() {
        Transaction transaction = transaction("plata", "bankovni_transfer", "50000", true);
        transaction.setDate(new Date(System.currentTimeMillis() + DAY_MS));

        processor.process(List.of(transaction));

        assertFalse(transaction.isValid());
        assertEquals("pogresan_datum", transaction.getError());
        assertNull(transaction.getCategory());
    }

    @Test
    void shouldHandleAllSevenCategoriesAndAggregateBalances() {
        List<Transaction> transactions = List.of(
                transactionAt("prodaja", "elektronsko_placanje", "180000", true, hoursAgo(9)),
                transactionAt("kupovina", "cek", "55000", false, hoursAgo(8)),
                transactionAt("plata", "bankovni_transfer", "75000", true, hoursAgo(7)),
                transactionAt("kredit", "bankovni_transfer", "120000", true, hoursAgo(6)),
                transactionAt("otplata_kredita", "bankovni_transfer", "20000", true, hoursAgo(5)),
                transactionAt("porez", "bankovni_transfer", "30000", true, hoursAgo(4)),
                transactionAt("donacija", "bankovni_transfer", "10000", false, hoursAgo(3)),
                transactionAt("pozajmica", "bankovni_transfer", "40000", false, hoursAgo(2)),
                transactionAt("povracaj", "gotovina", "15000", true, hoursAgo(1))
        );

        FinancialSummary summary = processor.process(transactions);

        assertTrue(transactions.stream().allMatch(Transaction::isValid));
        assertEquals(new BigDecimal("140000"), summary.getCategoryBalances().get("kredit"));
        assertEquals(new BigDecimal("15000"), summary.getCategoryBalances().get("povracaj"));
        assertEquals(7, summary.getCategoryBalances().size());
    }

    @Test
    void shouldTriggerCepLargeTransactions() {
        List<Transaction> transactions = List.of(
                transactionAt("kupovina", "bankovni_transfer", "120000", true, hoursAgo(5)),
                transactionAt("prodaja", "bankovni_transfer", "150000", true, hoursAgo(3)),
                transactionAt("kupovina", "kartica", "180000", false, hoursAgo(1))
        );

        FinancialSummary summary = processor.process(transactions);

        assertTrue(summary.getWarnings().contains("vise_velikih_transakcija_u_kratkom_periodu"));
        assertTrue(summary.getWarnings().contains("sumnjiva_aktivnost"));
    }

    @Test
    void shouldTriggerCepRepeatedPurchases() {
        List<Transaction> transactions = List.of(
                transactionAt("kupovina", "kartica", "10000", true, hoursAgo(6)),
                transactionAt("kupovina", "kartica", "11000", true, hoursAgo(5)),
                transactionAt("kupovina", "kartica", "12000", true, hoursAgo(4)),
                transactionAt("kupovina", "kartica", "13000", true, hoursAgo(3)),
                transactionAt("kupovina", "kartica", "14000", true, hoursAgo(2)),
                transactionAt("kupovina", "kartica", "15000", true, hoursAgo(1))
        );

        FinancialSummary summary = processor.process(transactions);

        assertTrue(summary.getWarnings().contains("ucestalo_ponavljanje_transakcija"));
    }

    @Test
    void shouldTriggerCepRiskyCash() {
        List<Transaction> transactions = List.of(
                transactionAt("kupovina", "gotovina", "110000", false, hoursAgo(6)),
                transactionAt("kupovina", "gotovina", "135000", false, hoursAgo(4)),
                transactionAt("kupovina", "gotovina", "160000", true, hoursAgo(2)),
                transactionAt("kupovina", "gotovina", "200000", false, hoursAgo(1))
        );

        FinancialSummary summary = processor.process(transactions);

        assertTrue(summary.getWarnings().contains("povecan_broj_velikih_gotovinskih_transakcija"));
        assertTrue(summary.getWarnings().contains("rizicno_ponasanje"));
        assertTrue(summary.getWarnings().contains("vise_velikih_transakcija_u_kratkom_periodu"));
    }

    @Test
    void shouldTriggerCepSuddenExpenseIncrease() {
        List<Transaction> transactions = List.of(
                transactionAt("kupovina", "bankovni_transfer", "60000", true, daysAgo(11)),
                transactionAt("kupovina", "gotovina", "40000", true, daysAgo(9)),
                transactionAt("kupovina", "bankovni_transfer", "90000", true, daysAgo(3)),
                transactionAt("plata", "bankovni_transfer", "70000", true, daysAgo(1))
        );

        FinancialSummary summary = processor.process(transactions);

        assertTrue(summary.getWarnings().contains("nagli_rast_rashoda"));
    }

    @Test
    void shouldSeedInitialStoreWithDerivedConclusions() {
        ProcessingResponse state = storeService.getCurrentState();
        assertEquals(10, state.transactions().size());
        assertNotNull(state.summary().getFinancialState());
        assertEquals(7, state.summary().getCategoryBalances().size());
        assertTrue(state.transactions().stream().allMatch(Transaction::isValid));
    }

    @Test
    void shouldHandleEdgeCasesCorrectly() {
        Transaction exactThreshold = transactionAt("kupovina", "gotovina", "100000", true, hoursAgo(4));
        Transaction overThreshold = transactionAt("kupovina", "gotovina", "100000.01", true, hoursAgo(3));
        Transaction zeroAmount = transactionAt("prodaja", "bankovni_transfer", "0", true, hoursAgo(2));
        Transaction negativeAmount = transactionAt("kupovina", "gotovina", "-5000", true, hoursAgo(1));
        Transaction futureDate = transactionAt("plata", "bankovni_transfer", "50000", true, new Date(System.currentTimeMillis() + DAY_MS));
        Transaction missingDate = transactionAt("kupovina", "kartica", "12000", true, null);

        processor.process(List.of(exactThreshold, overThreshold, zeroAmount, negativeAmount, futureDate, missingDate));

        assertFalse(exactThreshold.isLargeTransaction());
        assertTrue(overThreshold.isLargeTransaction());
        assertTrue(zeroAmount.isValid());
        assertFalse(negativeAmount.isValid());
        assertEquals("nevalidan_unos", negativeAmount.getError());
        assertFalse(futureDate.isValid());
        assertEquals("pogresan_datum", futureDate.getError());
        assertFalse(missingDate.isValid());
        assertEquals("nedostaje_datum", missingDate.getError());
    }

    private Transaction transaction(String type, String paymentMethod, String amount, boolean pdv) {
        return transactionAt(type, paymentMethod, amount, pdv, new Date());
    }

    private Transaction transactionAt(String type, String paymentMethod, String amount, boolean pdv, Date date) {
        Transaction transaction = new Transaction();
        transaction.setType(type);
        transaction.setPaymentMethod(paymentMethod);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDate(date);
        transaction.setPdv(pdv);
        return transaction;
    }

    private Date hoursAgo(int hours) {
        return new Date(System.currentTimeMillis() - hours * HOUR_MS);
    }

    private Date daysAgo(int days) {
        return new Date(System.currentTimeMillis() - days * DAY_MS);
    }
}
