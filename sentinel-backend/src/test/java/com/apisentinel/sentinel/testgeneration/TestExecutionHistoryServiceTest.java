package com.apisentinel.sentinel.testgeneration;

import com.apisentinel.sentinel.repository.TestExecutionRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class TestExecutionHistoryServiceTest {

    @Test
    void shouldPersistExecutionResultsWithTheirTestMetadata() {
        TestExecutionRepository repository = mock(TestExecutionRepository.class);
        when(repository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        TestExecutionHistoryService service = new TestExecutionHistoryService(repository);

        SecurityTestCase testCase = new SecurityTestCase(
                "BOLA-user-a-invoice-202", "BOLA", "user-a", "GET",
                "/api/invoices/202", "invoice-202", "Cross-identity access", 404);
        TestExecutionResult result = new TestExecutionResult(
                "BOLA-user-a-invoice-202", "user-a", "/api/invoices/202",
                404, 200, false, "{\"invoice\":202}", Instant.now());

        List<TestExecutionEntity> saved = service.saveRun(List.of(testCase), List.of(result));

        assertEquals(1, saved.size());
        assertEquals(result.testId(), saved.get(0).getTestId());
        assertEquals("BOLA", saved.get(0).getTestType());
        assertEquals("user-a", saved.get(0).getIdentity());
        assertEquals(200, saved.get(0).getActualStatus());
        assertFalse(saved.get(0).isPassed());
        assertNotNull(saved.get(0).getRunId());
        verify(repository).saveAll(anyList());
    }

    @Test
    void shouldRejectResultsWithoutMatchingTestCases() {
        TestExecutionRepository repository = mock(TestExecutionRepository.class);
        TestExecutionHistoryService service = new TestExecutionHistoryService(repository);
        TestExecutionResult result = new TestExecutionResult(
                "unknown", "user-a", "/api/items/1", 404, 200,
                false, "evidence", Instant.now());

        assertThrows(IllegalArgumentException.class,
                () -> service.saveRun(List.of(), List.of(result)));
        verifyNoInteractions(repository);
    }
}
