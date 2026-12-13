package com.pup.bataan.cosmos.controller;

import com.pup.bataan.cosmos.dto.response.ArchiveRecordResponse;
import com.pup.bataan.cosmos.service.ArchiveService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/archive")
@RequiredArgsConstructor
public class ArchiveController {

    private final ArchiveService archiveService;

    @GetMapping
    public ResponseEntity<List<ArchiveRecordResponse>> getAll() {
        return ResponseEntity.ok(archiveService.getAll());
    }

    @PostMapping("/{type}/{id}")
    public ResponseEntity<Void> archive(@PathVariable String type, @PathVariable Long id) {
        archiveService.archive(type, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{type}/{id}/restore")
    public ResponseEntity<Void> restore(@PathVariable String type, @PathVariable Long id) {
        archiveService.restore(type, id);
        return ResponseEntity.noContent().build();
    }
}
