package io.github.bambino48.financecli.application.port.in;

import java.util.List;

@FunctionalInterface
public interface ReadCategorySpendingUseCase {
    List<CategorySpending> read(CashFlowQuery period);
}
