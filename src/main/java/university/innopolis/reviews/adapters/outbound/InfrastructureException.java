package university.innopolis.reviews.adapters.outbound;

public final class InfrastructureException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public InfrastructureException(String operation, Throwable cause) { super(operation, cause); }
}
