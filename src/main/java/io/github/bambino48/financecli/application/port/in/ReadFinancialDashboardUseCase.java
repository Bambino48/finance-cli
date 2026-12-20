package io.github.bambino48.financecli.application.port.in;

/** Reads the financial dashboard from a consistent account snapshot. */
@FunctionalInterface
public interface ReadFinancialDashboardUseCase {
    FinancialDashboard read();
}
