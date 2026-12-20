package io.github.bambino48.financecli.application.port.in;

import java.util.List;

@FunctionalInterface
public interface CompareCashFlowUseCase {
    List<CashFlowComparison> compare(CashFlowQuery baseline, CashFlowQuery comparison);
}
