package io.github.bambino48.financecli.domain.model;

import java.util.Objects;

/** The complete immutable result of a validated transfer calculation. */
public final class TransferResult {

    private final Transfer transfer;
    private final Account source;
    private final Account destination;

    TransferResult(Transfer transfer, Account source, Account destination) {
        this.transfer = Objects.requireNonNull(transfer, "transfer must not be null");
        this.source = Objects.requireNonNull(source, "source must not be null");
        this.destination = Objects.requireNonNull(destination, "destination must not be null");
    }

    public Transfer transfer() {
        return transfer;
    }

    public Account source() {
        return source;
    }

    public Account destination() {
        return destination;
    }
}
