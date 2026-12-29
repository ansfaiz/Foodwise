package com.foodwise.backend.feedback;

import com.foodwise.backend.feedback.dto.FeedbackPatchRequest;
import com.foodwise.backend.feedback.dto.FeedbackResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @GetMapping
    public ResponseEntity<FeedbackResponse> getFeedback(@PathVariable Long eventId) {
        return ResponseEntity.ok(feedbackService.getFeedback(eventId));
    }

    @PutMapping
    public ResponseEntity<FeedbackResponse> submitFeedback(
            @PathVariable Long eventId,
            @Valid @RequestBody FeedbackPatchRequest request) {
        return ResponseEntity.ok(feedbackService.submitFeedback(eventId, request));
    }
}
