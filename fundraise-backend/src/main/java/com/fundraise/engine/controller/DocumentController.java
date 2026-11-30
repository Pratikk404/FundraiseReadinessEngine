package com.fundraise.engine.controller;

import com.fundraise.engine.dto.DocumentDto;
import com.fundraise.engine.entity.Document;
import com.fundraise.engine.entity.User;
import com.fundraise.engine.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@Tag(name = "Documents", description = "Upload and manage compliance documents")
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping("/upload/{companyId}")
    @Operation(summary = "Upload document", description = "Upload a cap table, incorporation certificate, board resolution, or financial statement.")
    public ResponseEntity<DocumentDto> uploadDocument(
            @PathVariable UUID companyId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("type") Document.DocumentType type,
            @AuthenticationPrincipal User user) {

        Document document = documentService.uploadDocument(companyId, file, type, user);
        return ResponseEntity.ok(DocumentDto.fromEntity(document));
    }

    @GetMapping("/company/{companyId}")
    @Operation(summary = "List company documents", description = "Get all uploaded documents for a specific company.")
    public ResponseEntity<List<DocumentDto>> getDocuments(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(documentService.getDocumentsByCompany(companyId, user));
    }

    @GetMapping("/{documentId}")
    @Operation(summary = "Get document", description = "Get details of a specific document including parsing status.")
    public ResponseEntity<DocumentDto> getDocument(
            @PathVariable UUID documentId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(documentService.getDocumentById(documentId, user));
    }
}
