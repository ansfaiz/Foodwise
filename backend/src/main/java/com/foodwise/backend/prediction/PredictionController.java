package com.foodwise.backend.prediction;

import com.foodwise.backend.prediction.dto.PredictionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionFacade predictionFacade;

    @PostMapping
    public ResponseEntity<PredictionResponse> generatePrediction(@PathVariable Long eventId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(predictionFacade.generatePrediction(eventId));
    }

    @GetMapping("/latest")
    public ResponseEntity<PredictionResponse> getLatestPrediction(@PathVariable Long eventId) {
        return ResponseEntity.ok(predictionFacade.getLatestPrediction(eventId));
    }
}
