package com.fishcaring.service;

import static org.mockito.Mockito.verify;

import com.fishcaring.repository.FeedbackRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-21T01:00:00Z"), ZoneOffset.UTC);

    @Mock
    private FeedbackRepository feedbacks;

    @Test
    void submitTrimsTheMessageAndStampsItWithTheClock() {
        FeedbackService service = new FeedbackService(feedbacks, CLOCK);

        service.submit(7L, "  Thêm nhắc kiểm tra nhiệt độ  \n");

        verify(feedbacks).insert(7L, "Thêm nhắc kiểm tra nhiệt độ", LocalDateTime.of(2026, 11, 21, 1, 0));
    }
}
