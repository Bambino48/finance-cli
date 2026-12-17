package io.github.bambino48.financecli.application.port.out;

/** Injectable source of typed identifiers. */
@FunctionalInterface
public interface IdentifierGenerator<T> {

    T next();
}
