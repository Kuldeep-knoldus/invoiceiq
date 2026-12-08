package com.nashtech.invoiceiq.aiassistant.api;

import com.nashtech.invoiceiq.aiassistant.application.AiAssistantService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/assistant")
@RequiredArgsConstructor
public class AiAssistantController {

    private final AiAssistantService assistantService;

    @PostMapping("/query")
    public AiAssistantService.AssistantResponse query(@Valid @RequestBody AssistantQueryRequest request) {
        return assistantService.answerQuestion(
                request.question(), request.fromDate(), request.toDate(), request.useLlm());
    }

    public record AssistantQueryRequest(
            @NotBlank @Size(max = 500) String question,
            LocalDate fromDate,
            LocalDate toDate,
            Boolean useLlm
    ) {
    }
}
