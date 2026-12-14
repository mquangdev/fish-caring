package com.fishcaring.service;

import com.fishcaring.repository.FeedbackRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the messages users send to the developer. There is nothing to list or edit from the app. */
@Service
public class FeedbackService {

    private final FeedbackRepository feedbacks;
    private final Clock clock;

    public FeedbackService(FeedbackRepository feedbacks, Clock clock) {
        this.feedbacks = feedbacks;
        this.clock = clock;
    }

    @Transactional
    public void submit(long userId, String message) {
        feedbacks.insert(userId, message.trim(), LocalDateTime.now(clock));
    }
}
