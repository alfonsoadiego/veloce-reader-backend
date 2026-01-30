package com.veloce.reader.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.veloce.reader.dto.request.UpdateProgressRequest;
import com.veloce.reader.dto.response.ReadingProgressResponse;
import com.veloce.reader.exception.GlobalExceptionHandler;
import com.veloce.reader.service.ReadingProgressService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for ReaderController - Happy Path scenarios.
 * Error handling is tested in GlobalExceptionHandlerTest.
 */
@WebMvcTest(ReaderController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("ReaderController")
class ReaderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ReadingProgressService readingProgressService;

    private static final String TEST_USER_ID = "test-user-id";
    private static final String BOOK_ID = "test-book-123";
    private static final String CHAPTER_ID = "chapter-1";
    private static final Instant LAST_READ_AT = Instant.parse("2024-01-15T10:30:00Z");

    // ============ Helper Methods ============

    private ReadingProgressResponse createProgressResponse(int position, double percentage) {
        return ReadingProgressResponse.builder()
                .bookId(BOOK_ID)
                .position(position)
                .chapterId(CHAPTER_ID)
                .percentage(percentage)
                .wpm(300)
                .estimatedMinutesRemaining(15)
                .lastReadAt(LAST_READ_AT)
                .build();
    }

    private UpdateProgressRequest createUpdateRequest(int position, String chapterId, int wpm) {
        return UpdateProgressRequest.builder()
                .position(position)
                .chapterId(chapterId)
                .wpm(wpm)
                .build();
    }

    // ============ GET /api/reader/{bookId}/progress ============

    @Nested
    @DisplayName("GET /api/reader/{bookId}/progress")
    class GetProgress {

        @Test
        @DisplayName("given existing progress when getting then returns progress")
        void givenExistingProgress_whenGetting_thenReturnsProgress() throws Exception {
            // Given
            ReadingProgressResponse response = createProgressResponse(500, 25.5);
            when(readingProgressService.getProgress(BOOK_ID, TEST_USER_ID)).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.bookId").value(BOOK_ID))
                    .andExpect(jsonPath("$.position").value(500))
                    .andExpect(jsonPath("$.chapterId").value(CHAPTER_ID))
                    .andExpect(jsonPath("$.percentage").value(25.5))
                    .andExpect(jsonPath("$.wpm").value(300))
                    .andExpect(jsonPath("$.estimatedMinutesRemaining").value(15))
                    .andExpect(jsonPath("$.lastReadAt").isNotEmpty());

            verify(readingProgressService).getProgress(BOOK_ID, TEST_USER_ID);
        }

        @Test
        @DisplayName("given new book when getting progress then returns initial progress")
        void givenNewBook_whenGettingProgress_thenReturnsInitialProgress() throws Exception {
            // Given
            ReadingProgressResponse newProgress = ReadingProgressResponse.builder()
                    .bookId(BOOK_ID)
                    .position(0)
                    .chapterId("chapter-1")
                    .percentage(0.0)
                    .wpm(250)
                    .estimatedMinutesRemaining(60)
                    .lastReadAt(Instant.now())
                    .build();
            when(readingProgressService.getProgress(BOOK_ID, TEST_USER_ID)).thenReturn(newProgress);

            // When & Then
            mockMvc.perform(get("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bookId").value(BOOK_ID))
                    .andExpect(jsonPath("$.position").value(0))
                    .andExpect(jsonPath("$.percentage").value(0.0));
        }

        @Test
        @DisplayName("given completed book when getting progress then returns 100 percent")
        void givenCompletedBook_whenGettingProgress_thenReturns100Percent() throws Exception {
            // Given
            ReadingProgressResponse response = ReadingProgressResponse.builder()
                    .bookId(BOOK_ID)
                    .position(10000)
                    .chapterId("chapter-final")
                    .percentage(100.0)
                    .wpm(300)
                    .estimatedMinutesRemaining(0)
                    .lastReadAt(LAST_READ_AT)
                    .build();
            when(readingProgressService.getProgress(BOOK_ID, TEST_USER_ID)).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.percentage").value(100.0))
                    .andExpect(jsonPath("$.estimatedMinutesRemaining").value(0));
        }

        @Test
        @DisplayName("given uuid book id when getting progress then returns progress")
        void givenUuidBookId_whenGettingProgress_thenReturnsProgress() throws Exception {
            // Given
            String uuid = "550e8400-e29b-41d4-a716-446655440000";
            ReadingProgressResponse response = ReadingProgressResponse.builder()
                    .bookId(uuid)
                    .position(50)
                    .chapterId(CHAPTER_ID)
                    .percentage(5.0)
                    .wpm(250)
                    .estimatedMinutesRemaining(20)
                    .lastReadAt(LAST_READ_AT)
                    .build();
            when(readingProgressService.getProgress(uuid, TEST_USER_ID)).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/reader/{bookId}/progress", uuid)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bookId").value(uuid));

            verify(readingProgressService).getProgress(uuid, TEST_USER_ID);
        }
    }

    // ============ PUT /api/reader/{bookId}/progress ============

    @Nested
    @DisplayName("PUT /api/reader/{bookId}/progress")
    class UpdateProgress {

        @Test
        @DisplayName("given valid request when updating progress then returns updated progress")
        void givenValidRequest_whenUpdatingProgress_thenReturnsUpdatedProgress() throws Exception {
            // Given
            UpdateProgressRequest request = createUpdateRequest(100, CHAPTER_ID, 300);
            ReadingProgressResponse response = createProgressResponse(100, 10.0);
            when(readingProgressService.updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID)))
                    .thenReturn(response);

            // When & Then
            mockMvc.perform(put("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bookId").value(BOOK_ID))
                    .andExpect(jsonPath("$.position").value(100))
                    .andExpect(jsonPath("$.wpm").value(300));

            verify(readingProgressService).updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID));
        }

        @Test
        @DisplayName("given position zero when updating progress then accepts start of book")
        void givenPositionZero_whenUpdatingProgress_thenAcceptsStartOfBook() throws Exception {
            // Given
            UpdateProgressRequest request = createUpdateRequest(0, CHAPTER_ID, 300);
            ReadingProgressResponse response = createProgressResponse(0, 0.0);
            when(readingProgressService.updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID)))
                    .thenReturn(response);

            // When & Then
            mockMvc.perform(put("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.position").value(0));
        }

        @Test
        @DisplayName("given minimum wpm when updating progress then accepts value")
        void givenMinimumWpm_whenUpdatingProgress_thenAcceptsValue() throws Exception {
            // Given
            UpdateProgressRequest request = createUpdateRequest(100, CHAPTER_ID, 50);
            ReadingProgressResponse response = ReadingProgressResponse.builder()
                    .bookId(BOOK_ID).position(100).chapterId(CHAPTER_ID).percentage(10.0)
                    .wpm(50).estimatedMinutesRemaining(100).lastReadAt(LAST_READ_AT).build();
            when(readingProgressService.updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID)))
                    .thenReturn(response);

            // When & Then
            mockMvc.perform(put("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.wpm").value(50));
        }

        @Test
        @DisplayName("given high wpm when updating progress then accepts value")
        void givenHighWpm_whenUpdatingProgress_thenAcceptsValue() throws Exception {
            // Given
            UpdateProgressRequest request = createUpdateRequest(100, CHAPTER_ID, 1000);
            ReadingProgressResponse response = ReadingProgressResponse.builder()
                    .bookId(BOOK_ID).position(100).chapterId(CHAPTER_ID).percentage(10.0)
                    .wpm(1000).estimatedMinutesRemaining(5).lastReadAt(LAST_READ_AT).build();
            when(readingProgressService.updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID)))
                    .thenReturn(response);

            // When & Then
            mockMvc.perform(put("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.wpm").value(1000));
        }

        @Test
        @DisplayName("given different chapter when updating progress then updates chapter")
        void givenDifferentChapter_whenUpdatingProgress_thenUpdatesChapter() throws Exception {
            // Given
            UpdateProgressRequest request = createUpdateRequest(500, "chapter-5", 350);
            ReadingProgressResponse response = ReadingProgressResponse.builder()
                    .bookId(BOOK_ID).position(500).chapterId("chapter-5").percentage(50.0)
                    .wpm(350).estimatedMinutesRemaining(10).lastReadAt(LAST_READ_AT).build();
            when(readingProgressService.updateProgress(eq(BOOK_ID), any(UpdateProgressRequest.class), eq(TEST_USER_ID)))
                    .thenReturn(response);

            // When & Then
            mockMvc.perform(put("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chapterId").value("chapter-5"));

            verify(readingProgressService).updateProgress(eq(BOOK_ID), argThat(req ->
                    req.getPosition() == 500 &&
                    "chapter-5".equals(req.getChapterId()) &&
                    req.getWpm() == 350
            ), eq(TEST_USER_ID));
        }
    }

    // ============ DELETE /api/reader/{bookId}/progress ============

    @Nested
    @DisplayName("DELETE /api/reader/{bookId}/progress")
    class DeleteProgress {

        @Test
        @DisplayName("given existing progress when deleting then returns no content")
        void givenExistingProgress_whenDeleting_thenReturnsNoContent() throws Exception {
            // Given
            doNothing().when(readingProgressService).deleteProgress(BOOK_ID, TEST_USER_ID);

            // When & Then
            mockMvc.perform(delete("/api/reader/{bookId}/progress", BOOK_ID)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            verify(readingProgressService).deleteProgress(BOOK_ID, TEST_USER_ID);
        }

        @Test
        @DisplayName("given uuid book id when deleting progress then deletes successfully")
        void givenUuidBookId_whenDeletingProgress_thenDeletesSuccessfully() throws Exception {
            // Given
            String uuid = "550e8400-e29b-41d4-a716-446655440000";
            doNothing().when(readingProgressService).deleteProgress(uuid, TEST_USER_ID);

            // When & Then
            mockMvc.perform(delete("/api/reader/{bookId}/progress", uuid)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isNoContent());

            verify(readingProgressService, times(1)).deleteProgress(uuid, TEST_USER_ID);
        }
    }
}
