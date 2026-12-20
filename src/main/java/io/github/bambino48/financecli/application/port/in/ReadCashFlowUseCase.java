package io.github.bambino48.financecli.application.port.in;

import java.util.List;

/** Returns external cash flow grouped and ordered by currency. */
@FunctionalInterface
public interface ReadCashFlowUseCase {
    List<CashFlowTotals> read(CashFlowQuery query);
}
