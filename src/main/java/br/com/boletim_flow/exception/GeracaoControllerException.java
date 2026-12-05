package br.com.boletim_flow.exception;

public class GeracaoControllerException extends RuntimeException {

	public GeracaoControllerException(String message) {
		super(message);
	}

	public GeracaoControllerException(String message, Throwable cause) {
		super(message, cause);
	}

}
