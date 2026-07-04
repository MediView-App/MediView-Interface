package com.mediview.domain.document.service;

import com.mediview.domain.document.dto.DocumentCreateRequest;
import com.mediview.domain.document.dto.DocumentResponse;
import com.mediview.domain.document.dto.DocumentUpdateRequest;
import com.mediview.domain.document.dto.MyDocumentResponse;

import java.util.List;

public interface DocumentService {

    DocumentResponse createDocument(DocumentCreateRequest request);

    DocumentResponse updateDocument(Long id, DocumentUpdateRequest request);

    DocumentResponse approveDocument(Long id);

    DocumentResponse getDocument(Long id);

    /** 로그인한 환자에게 발급된 서류 목록. */
    List<MyDocumentResponse> getMyDocuments();
}
