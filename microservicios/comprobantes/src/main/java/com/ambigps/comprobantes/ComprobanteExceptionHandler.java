package com.ambigps.comprobantes;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

@RestControllerAdvice
public class ComprobanteExceptionHandler {

    @ExceptionHandler(IOException.class)
    public ProblemDetail falloPdf(IOException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "No se pudo generar el comprobante PDF.");
    }
}
