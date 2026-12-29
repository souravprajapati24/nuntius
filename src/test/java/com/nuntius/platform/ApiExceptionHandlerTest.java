package com.nuntius.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuntius.platform.error.ApiException;
import com.nuntius.platform.error.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void databaseUnavailableMapsTo503WithoutLeakingDetails() {
        ResponseEntity<ProblemDetail> response =
                handler.handleDatabaseUnavailable(new CannotCreateTransactionException("jdbc:postgresql://secret-host"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody().getProperties()).containsEntry("code", "SERVICE_UNAVAILABLE");
        assertThat(response.getBody().getDetail()).doesNotContain("secret-host");
    }

    @Test
    void resourceFailureAlsoMapsTo503() {
        ResponseEntity<ProblemDetail> response =
                handler.handleDatabaseUnavailable(new DataAccessResourceFailureException("down"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void unexpectedErrorsGiveAGenericBody() {
        ResponseEntity<ProblemDetail> response = handler.handleUnexpected(new IllegalStateException("password=hunter2"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(response.getBody().getDetail()).doesNotContain("hunter2");
    }

    @Test
    void apiExceptionKeepsItsStatusAndCode() {
        ResponseEntity<ProblemDetail> response = handler.handleApi(ApiException.forbidden());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getProperties()).containsEntry("code", "FORBIDDEN");
    }
}
