package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.Currency;

/** Reads the total posted expenses across accounts for one category, period and currency. */
public interface BudgetSpendingRepository {
    Money sumExpenses(CategoryId categoryId, BudgetPeriod period, Currency currency);
}
