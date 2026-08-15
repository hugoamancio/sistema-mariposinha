package br.sistema.application.usecase;

/**
 * Application-layer entry point for a single use case.
 */
public interface UseCase<I, O> {

    O execute(I input);
}
