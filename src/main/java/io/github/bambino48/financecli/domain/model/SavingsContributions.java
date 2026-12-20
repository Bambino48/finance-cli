package io.github.bambino48.financecli.domain.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** An immutable contribution history and exact collected amount for a single goal. */
public final class SavingsContributions {
    private final SavingsGoal goal;
    private final List<SavingsContribution> entries;
    private final Money total;

    public SavingsContributions(SavingsGoal goal, List<SavingsContribution> entries) {
        this.goal = Objects.requireNonNull(goal, "goal must not be null");
        this.entries = List.copyOf(entries);
        var identifiers = new HashSet<UUID>();
        Money collected = Money.zero(goal.target().currency());
        for (SavingsContribution entry : this.entries) {
            if (!goal.id().equals(entry.goalId())) {
                throw new IllegalArgumentException("Contribution belongs to a different savings goal");
            }
            if (!identifiers.add(entry.id())) {
                throw new IllegalArgumentException("Duplicate savings contribution identifier");
            }
            collected = collected.add(entry.amount());
        }
        this.total = collected;
    }

    public SavingsContributions record(SavingsContribution contribution) {
        var updated = new ArrayList<>(entries);
        updated.add(Objects.requireNonNull(contribution, "contribution must not be null"));
        return new SavingsContributions(goal, updated);
    }

    public SavingsGoal goal() {
        return goal;
    }

    public List<SavingsContribution> entries() {
        return entries;
    }

    public Money total() {
        return total;
    }

    public SavingsProgress progress() {
        return new SavingsProgress(goal, total);
    }
}
