package io.github.bambino48.financecli.application.port.in;

/** Cash flow in one currency for the baseline and comparison periods. */
public record CashFlowComparison(CashFlowTotals baseline, CashFlowTotals comparison) {
    public CashFlowTotals change() {
        return new CashFlowTotals(
                comparison.income().subtract(baseline.income()),
                comparison.expenses().subtract(baseline.expenses()));
    }
}
