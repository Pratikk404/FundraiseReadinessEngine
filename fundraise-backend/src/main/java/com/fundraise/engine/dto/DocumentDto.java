package com.fundraise.engine.dto;

import com.fundraise.engine.entity.Document;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@AllArgsConstructor
@Builder
public class DocumentDto {
    private UUID id;
    private UUID companyId;
    private Document.DocumentType type;
    private String filename;
    private Document.ProcessingStatus processingStatus;
    private LocalDateTime uploadDate;

    public static DocumentDto fromEntity(Document document) {
        return DocumentDto.builder()
                .id(document.getId())
                .companyId(document.getCompany() != null ? document.getCompany().getId() : null)
                .type(document.getType())
                .filename(document.getFilename())
                .processingStatus(document.getProcessingStatus())
                .uploadDate(document.getUploadDate())
                .build();
    }
}
