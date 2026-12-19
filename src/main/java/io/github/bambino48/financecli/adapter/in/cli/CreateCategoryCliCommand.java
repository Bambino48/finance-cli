package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.application.exception.CategoryAlreadyExistsException;
import io.github.bambino48.financecli.application.port.in.CreateCategoryCommand;
import io.github.bambino48.financecli.application.port.in.CreateCategoryUseCase;
import io.github.bambino48.financecli.application.service.CreateCategoryService;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "create", description = "Create an income or expense category.")
final class CreateCategoryCliCommand implements Callable<Integer> {
    private final Supplier<CreateCategoryUseCase> service;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--name", required = true, description = "Category name.")
    private String name;

    @Option(names = "--type", required = true, description = "Category type: ${COMPLETION-CANDIDATES}.")
    private CategoryType type;

    CreateCategoryCliCommand() {
        this(() -> new CreateCategoryService(
                new PostgreSqlCategoryRepository(AccountCommands.dataSource(System.getenv())),
                () -> new CategoryId(UUID.randomUUID())));
    }

    CreateCategoryCliCommand(Supplier<CreateCategoryUseCase> service) {
        this.service = service;
    }

    @Override
    public Integer call() {
        CreateCategoryCommand command;
        try {
            command = new CreateCategoryCommand(new CategoryName(name), type);
        } catch (IllegalArgumentException exception) {
            return error("Invalid category name.", 2);
        }

        try {
            var category = service.get().create(command);
            spec.commandLine()
                    .getOut()
                    .printf(
                            "%s\t%s\t%s%n",
                            category.id().value(), category.name().value(), category.type());
            return 0;
        } catch (CategoryAlreadyExistsException exception) {
            return error("A category with that name already exists for this type.", 1);
        } catch (RuntimeException exception) {
            return error("Could not create the category. Check the local PostgreSQL configuration and schema.", 1);
        }
    }

    private int error(String message, int code) {
        spec.commandLine().getErr().println(message);
        return code;
    }
}
