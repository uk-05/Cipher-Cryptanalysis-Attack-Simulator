package model;

import java.time.LocalDateTime;

public class HistoryEntry {
    private final int id;
    private final String cipherName, operation, keyUsed, inputText, outputText;
    private final LocalDateTime createdAt;

    public HistoryEntry(int id, String cipherName, String operation, String keyUsed,
                        String inputText, String outputText, LocalDateTime createdAt) {
        this.id = id;
        this.cipherName = cipherName;
        this.operation = operation;
        this.keyUsed = keyUsed;
        this.inputText = inputText;
        this.outputText = outputText;
        this.createdAt = createdAt;
    }

    public int getId()                  { return id; }
    public String getCipherName()       { return cipherName; }
    public String getOperation()        { return operation; }
    public String getKeyUsed()          { return keyUsed; }
    public String getInputText()        { return inputText; }
    public String getOutputText()       { return outputText; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}