package com.kh.chamreunvira.springboot.mapper.exception;

import com.kh.chamreunvira.springboot.data.ApiResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CustomMessageException.class)
    public ResponseEntity<ApiResponse<CustomMessageException>> handleCustomMessageException(CustomMessageException ex) {
        HttpStatus resolved = HttpStatus.resolve(ex.getStatus());
        HttpStatus status = resolved != null && resolved.isError() ? resolved : HttpStatus.BAD_REQUEST;
        CustomMessageException customMessageException = new CustomMessageException();
        customMessageException.setMessage(ex.getMessage());
        customMessageException.setStatus(status.value());
        return new ResponseEntity<>(ApiResponse.error("Error.", customMessageException), status);
    }

    @ExceptionHandler(UploadValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleUploadValidationException(UploadValidationException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage()));
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ApiResponse.error("Uploaded file is too large."));
    }

}
