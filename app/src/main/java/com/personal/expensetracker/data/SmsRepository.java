package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;

import java.util.List;
import java.util.Locale;

public final class SmsRepository {
    private final SmsDao smsDao;
    private final TransactionDao transactionDao;
    private final AccountDao accountDao;
    private final CategoryDao categoryDao;
    private final TransactionRepository transactionRepository;

    public SmsRepository(AppDatabase database) {
        smsDao = database.smsDao();
        transactionDao = database.transactionDao();
        accountDao = database.accountDao();
        categoryDao = database.categoryDao();
        transactionRepository = new TransactionRepository(database);
    }

    public LiveData<List<SmsSenderEntity>> observeSenders() {
        return smsDao.observeSenders();
    }

    public LiveData<List<SmsCandidateEntity>> observeCandidates() {
        return smsDao.observeCandidates();
    }

    public List<AccountEntity> getActiveAccounts() {
        return accountDao.findAllActive();
    }

    public List<CategoryEntity> getCategories() {
        return categoryDao.findAll();
    }

    public void addSender(String address) {
        String normalizedAddress = normalizeSender(address);
        if (normalizedAddress.isEmpty()) {
            throw new IllegalArgumentException("Enter a sender ID.");
        }
        if (normalizedAddress.length() > 128) {
            throw new IllegalArgumentException("Sender ID must be 128 characters or fewer.");
        }
        long inserted = smsDao.insertSender(new SmsSenderEntity(
                address.trim(),
                normalizedAddress,
                System.currentTimeMillis()));
        if (inserted == -1) {
            throw new IllegalArgumentException("That sender is already approved.");
        }
    }

    public void deleteSender(long senderId) {
        if (smsDao.deleteSender(senderId) != 1) {
            throw new IllegalStateException("The approved sender no longer exists.");
        }
    }

    public void deleteCandidate(long candidateId) {
        if (smsDao.deleteCandidate(candidateId) != 1) {
            throw new IllegalStateException("The SMS draft no longer exists.");
        }
    }

    public void confirmIncomeOrExpense(long candidateId, TransactionEntity transaction) {
        SmsCandidateEntity candidate = requireCandidate(candidateId);
        String reference = referenceFor(candidate);
        if (transactionDao.findByReference(reference) == null) {
            transaction.reference = reference;
            transaction.transactionDate = candidate.receivedAt;
            transactionRepository.saveRecognizedIncomeOrExpense(transaction);
        }
        deleteCandidate(candidateId);
    }

    public void confirmTransfer(
            long candidateId,
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas) {
        SmsCandidateEntity candidate = requireCandidate(candidateId);
        String reference = referenceFor(candidate);
        if (transactionDao.findByReference(reference) == null) {
            transactionRepository.saveRecognizedTransfer(
                    sourceAccountId,
                    destinationAccountId,
                    amountPesewas,
                    null,
                    candidate.receivedAt,
                    reference);
        }
        deleteCandidate(candidateId);
    }

    private SmsCandidateEntity requireCandidate(long candidateId) {
        SmsCandidateEntity candidate = smsDao.findCandidate(candidateId);
        if (candidate == null) {
            throw new IllegalStateException("The SMS draft no longer exists.");
        }
        return candidate;
    }

    private String referenceFor(SmsCandidateEntity candidate) {
        return "SMS:" + candidate.sourceFingerprint;
    }

    private String normalizeSender(String address) {
        return address == null ? "" : address.trim().toUpperCase(Locale.ROOT);
    }
}
