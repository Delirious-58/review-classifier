package university.innopolis.reviews.adapters.outbound;

public final class InfrastructureException extends RuntimeException {
    public InfrastructureException(String operation, Throwable cause) { super(operation, cause); }
}
