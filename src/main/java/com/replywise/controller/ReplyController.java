package com.replywise.controller;

import com.replywise.dto.Dtos.ReplyRequest;
import com.replywise.dto.Dtos.ReplyResponse;
import com.replywise.dto.Dtos.ToneInfo;
import com.replywise.model.Tone;
import com.replywise.service.ReplyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ReplyController {

    private final ReplyService replyService;

    public ReplyController(ReplyService replyService) {
        this.replyService = replyService;
    }

    @PostMapping("/replies")
    public ReplyResponse generate(@Valid @RequestBody ReplyRequest request) {
        return replyService.generateReply(request);
    }

    @GetMapping("/tones")
    public List<ToneInfo> tones() {
        return Arrays.stream(Tone.values()).map(t -> new ToneInfo(t.name(), t.getLabel())).toList();
    }
}
