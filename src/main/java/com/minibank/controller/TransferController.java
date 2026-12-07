package com.minibank.controller;

import com.minibank.dto.TransferRequest;
import com.minibank.service.TransferService;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/transfer")
public class TransferController {
    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public Map<String, String> transfer(@RequestBody TransferRequest request) {
        transferService.transfer(request.getFromAccountId(), request.getToAccountId(), request.getAmount());
        return Map.of("status", "OK");
    }
}
