package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitConfig;
import com.elearning.complaint.dto.*;
import com.elearning.complaint.entity.*;
import com.elearning.complaint.event.ComplaintCreatedPayload;
import com.elearning.complaint.event.ComplaintDomainEvent;
import com.elearning.complaint.event.ComplaintReplyAddedPayload;
import com.elearning.complaint.event.ComplaintStatusChangedPayload;
import com.elearning.complaint.exception.*;
import com.elearning.complaint.repository.*;
import com.elearning.complaint.security.AuthUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class ComplaintService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final ComplaintRepository complaintRepository;
    private final ComplaintReplyRepository replyRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final ComplaintStatusRepository statusRepository;
    private final UserDirectoryService userDirectoryService;
    private final ApplicationEventPublisher eventPublisher;

    public ComplaintService(ComplaintRepository complaintRepository,
                            ComplaintReplyRepository replyRepository,
                            ComplaintCategoryRepository categoryRepository,
                            ComplaintStatusRepository statusRepository,
                            UserDirectoryService userDirectoryService,
                            ApplicationEventPublisher eventPublisher) {
        this.complaintRepository = complaintRepository;
        this.replyRepository = replyRepository;
        this.categoryRepository = categoryRepository;
        this.statusRepository = statusRepository;
        this.userDirectoryService = userDirectoryService;
        this.eventPublisher = eventPublisher;
    }

    // ─── Reference Data & Categories CRUD ───────────────────────────────────────

    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream()
                .map(c -> new CategoryResponse(c.getId(), c.getLibelle()))
                .collect(Collectors.toList());
    }

    public CategoryResponse createCategory(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByLibelleIgnoreCase(name)) {
            throw new ConflictException("Une catégorie avec ce nom existe déjà : " + name);
        }
        ComplaintCategory category = ComplaintCategory.builder()
                .libelle(name)
                .build();
        ComplaintCategory saved = categoryRepository.save(category);
        return new CategoryResponse(saved.getId(), saved.getLibelle());
    }

    public CategoryResponse updateCategory(String id, CategoryRequest request) {
        ComplaintCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Catégorie introuvable : " + id));
        String name = request.name().trim();
        if (categoryRepository.existsByLibelleIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Une catégorie avec ce nom existe déjà : " + name);
        }
        category.setLibelle(name);
        ComplaintCategory saved = categoryRepository.save(category);
        return new CategoryResponse(saved.getId(), saved.getLibelle());
    }

    public void deleteCategory(String id) {
        ComplaintCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Catégorie introuvable : " + id));
        if (complaintRepository.existsByCategoryId(id)) {
            throw new ConflictException("Impossible de supprimer cette catégorie : elle est utilisée par au moins une réclamation.");
        }
        categoryRepository.delete(category);
    }

    @Transactional(readOnly = true)
    public List<StatusResponse> getAllStatuses() {
        return statusRepository.findAll().stream()
                .map(s -> new StatusResponse(s.getId(), s.getLibelle()))
                .collect(Collectors.toList());
    }

    // ─── Create Complaint ────────────────────────────────────────────────────────

    public ComplaintResponse createComplaint(CreateComplaintRequest request, AuthUser authUser) {
        if ("ADMIN".equals(authUser.role())) {
            throw new ForbiddenOperationException("Les administrateurs ne peuvent pas soumettre de réclamations.");
        }

        userDirectoryService.validateActiveUser(authUser.userId());

        ComplaintCategory category = categoryRepository.findById(request.categoryId().toString())
                .orElseThrow(() -> new ResourceNotFoundException("Catégorie introuvable : " + request.categoryId()));

        ComplaintStatus openStatus = statusRepository.findByLibelle("OPEN")
                .orElseThrow(() -> new ResourceNotFoundException("Statut OPEN introuvable. Veuillez initialiser les données."));

        Instant now = Instant.now();
        Complaint complaint = Complaint.builder()
                .reference(generateReference())
                .requesterId(authUser.userId())
                .subject(request.subject().trim())
                .description(request.description().trim())
                .category(category)
                .status(openStatus)
                .createdAt(now)
                .updatedAt(now)
                .build();

        Complaint saved = complaintRepository.save(complaint);
        eventPublisher.publishEvent(new ComplaintDomainEvent(
                RabbitConfig.ROUTING_COMPLAINT_CREATED,
                new ComplaintCreatedPayload(saved.getId(), saved.getReference(), saved.getRequesterId(), category.getLibelle())
        ));
        return toComplaintResponse(saved);
    }

    // ─── List Complaints ─────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaints(AuthUser authUser, String statusFilter) {
        List<Complaint> complaints;

        if (statusFilter != null && !statusFilter.isBlank()) {
            ComplaintStatus status = statusRepository.findByLibelle(statusFilter.trim().toUpperCase())
                    .orElseThrow(() -> new BadRequestException("Statut de filtre inconnu : " + statusFilter));

            if ("ADMIN".equals(authUser.role())) {
                complaints = complaintRepository.findByStatus(status);
            } else {
                complaints = complaintRepository.findByRequesterIdAndStatus(authUser.userId(), status);
            }
        } else {
            if ("ADMIN".equals(authUser.role())) {
                complaints = complaintRepository.findAll();
            } else {
                complaints = complaintRepository.findByRequesterId(authUser.userId());
            }
        }

        return complaints.stream()
                .map(this::toComplaintResponse)
                .collect(Collectors.toList());
    }

    // ─── Get Single Complaint ────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintById(String id, AuthUser authUser) {
        Complaint complaint = findComplaintById(id);
        checkOwnerOrAdmin(complaint, authUser);
        UserDirectoryService.AuthorLookupResult authorResult =
                userDirectoryService.fetchAuthorOrFallback(complaint.getRequesterId());
        return toComplaintResponse(complaint, authorResult.author(), authorResult.authorAvailable());
    }

    // ─── Update Complaint (Owner only, OPEN only) ────────────────────────────────

    public ComplaintResponse updateComplaint(String id, UpdateComplaintRequest request, AuthUser authUser) {
        Complaint complaint = findComplaintById(id);

        if (!complaint.getRequesterId().equals(authUser.userId())) {
            throw new ForbiddenOperationException("Seul le propriétaire peut modifier cette réclamation.");
        }

        String currentStatus = complaint.getStatus().getLibelle();
        if (!"OPEN".equals(currentStatus)) {
            throw new ConflictException("La réclamation ne peut être modifiée que si son statut est OPEN (statut actuel : " + currentStatus + ").");
        }

        ComplaintCategory category = categoryRepository.findById(request.categoryId().toString())
                .orElseThrow(() -> new ResourceNotFoundException("Catégorie introuvable : " + request.categoryId()));

        complaint.setSubject(request.subject().trim());
        complaint.setDescription(request.description().trim());
        complaint.setCategory(category);
        complaint.setUpdatedAt(Instant.now());

        return toComplaintResponse(complaintRepository.save(complaint));
    }

    // ─── Delete Complaint (Owner if OPEN, ADMIN always) ──────────────────────────

    public void deleteComplaint(String id, AuthUser authUser) {
        Complaint complaint = findComplaintById(id);
        boolean isOwner = complaint.getRequesterId().equals(authUser.userId());
        boolean isAdmin = "ADMIN".equals(authUser.role());

        if (!isOwner && !isAdmin) {
            throw new ForbiddenOperationException("Vous n'êtes pas autorisé à supprimer cette réclamation.");
        }

        String currentStatus = complaint.getStatus().getLibelle();
        if (!isAdmin && !"OPEN".equals(currentStatus)) {
            throw new ConflictException("Vous ne pouvez supprimer une réclamation que si son statut est OPEN (statut actuel : " + currentStatus + ").");
        }

        complaintRepository.delete(complaint);
    }

    // ─── Replies ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ReplyResponse> getReplies(String complaintId, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);
        checkOwnerOrAdmin(complaint, authUser);

        return complaint.getReplies().stream()
                .sorted(Comparator.comparing(ComplaintReply::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toReplyResponse)
                .collect(Collectors.toList());
    }

    public ReplyResponse addReply(String complaintId, ReplyRequest request, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);

        boolean isOwner = complaint.getRequesterId().equals(authUser.userId());
        boolean isAdmin = "ADMIN".equals(authUser.role());

        if (!isOwner && !isAdmin) {
            throw new ForbiddenOperationException("Vous n'êtes pas autorisé à répondre à cette réclamation.");
        }

        String currentStatus = complaint.getStatus().getLibelle();
        if ("ACCEPTED".equals(currentStatus) || "REJECTED".equals(currentStatus)) {
            throw new ConflictException("Impossible de répondre : la réclamation est déjà " + currentStatus + ".");
        }

        // If admin replies and status is OPEN → switch to IN_PROGRESS
        if (isAdmin && "OPEN".equals(currentStatus)) {
            ComplaintStatus inProgress = statusRepository.findByLibelle("IN_PROGRESS")
                    .orElseThrow(() -> new ResourceNotFoundException("Statut IN_PROGRESS introuvable."));
            complaint.setStatus(inProgress);
            complaint.setAssignedAdminId(authUser.userId());
        }

        complaint.setUpdatedAt(Instant.now());
        Complaint savedComplaint = complaintRepository.save(complaint);

        ComplaintReply reply = ComplaintReply.builder()
                .complaint(savedComplaint)
                .senderId(authUser.userId())
                .senderRole(authUser.role())
                .content(request.content().trim())
                .createdAt(Instant.now())
                .build();

        ComplaintReply savedReply = replyRepository.save(reply);
        savedComplaint.getReplies().add(savedReply);

        eventPublisher.publishEvent(new ComplaintDomainEvent(
                RabbitConfig.ROUTING_COMPLAINT_REPLY_ADDED,
                new ComplaintReplyAddedPayload(
                        savedComplaint.getId(),
                        savedComplaint.getReference(),
                        savedComplaint.getRequesterId(),
                        authUser.userId(),
                        authUser.role()
                )
        ));

        return toReplyResponse(savedReply);
    }

    public ReplyResponse updateReply(String complaintId, String replyId, ReplyRequest request, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);
        ComplaintReply reply = findReplyInComplaint(complaint, replyId);

        if (!reply.getSenderId().equals(authUser.userId())) {
            throw new ForbiddenOperationException("Seul l'auteur peut modifier cette réponse.");
        }

        String currentStatus = complaint.getStatus().getLibelle();
        if ("ACCEPTED".equals(currentStatus) || "REJECTED".equals(currentStatus)) {
            throw new ConflictException("Impossible de modifier une réponse : la réclamation est déjà " + currentStatus + ".");
        }

        reply.setContent(request.content().trim());
        complaint.setUpdatedAt(Instant.now());
        complaintRepository.save(complaint);

        return toReplyResponse(reply);
    }

    public void deleteReply(String complaintId, String replyId, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);
        ComplaintReply reply = findReplyInComplaint(complaint, replyId);

        boolean isAuthor = reply.getSenderId().equals(authUser.userId());
        boolean isAdmin = "ADMIN".equals(authUser.role());

        if (!isAuthor && !isAdmin) {
            throw new ForbiddenOperationException("Vous n'êtes pas autorisé à supprimer cette réponse.");
        }

        complaint.getReplies().remove(reply);
        complaint.setUpdatedAt(Instant.now());
        complaintRepository.save(complaint);
    }

    // ─── Admin: List, Assign, Status, Stats ──────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getAdminComplaints(String statusFilter, UUID categoryId, String query) {
        String normalizedStatus = null;
        if (statusFilter != null && !statusFilter.isBlank()) {
            ComplaintStatus status = statusRepository.findByLibelle(statusFilter.trim().toUpperCase())
                    .orElseThrow(() -> new BadRequestException("Statut de filtre inconnu : " + statusFilter));
            normalizedStatus = status.getLibelle();
        }

        String targetCategoryId = null;
        if (categoryId != null) {
            ComplaintCategory category = categoryRepository.findById(categoryId.toString())
                    .orElseThrow(() -> new BadRequestException("Catégorie de filtre inconnue : " + categoryId));
            targetCategoryId = category.getId();
        }

        String normalizedQuery = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        final String finalStatus = normalizedStatus;
        final String finalCategoryId = targetCategoryId;

        return complaintRepository.findAll().stream()
                .filter(c -> finalStatus == null || (c.getStatus() != null && finalStatus.equals(c.getStatus().getLibelle())))
                .filter(c -> finalCategoryId == null || (c.getCategory() != null && finalCategoryId.equals(c.getCategory().getId())))
                .filter(c -> normalizedQuery == null || (c.getSubject() != null && c.getSubject().toLowerCase().contains(normalizedQuery)))
                .map(this::toComplaintResponse)
                .collect(Collectors.toList());
    }

    public ComplaintResponse updateStatus(String complaintId, UpdateStatusRequest request, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);

        String newStatusLabel = request.status().trim().toUpperCase();
        if ("OPEN".equals(newStatusLabel) || (!List.of("IN_PROGRESS", "ACCEPTED", "REJECTED").contains(newStatusLabel))) {
            throw new BadRequestException("Statut invalide : '" + request.status() + "'. Valeurs acceptées : IN_PROGRESS, ACCEPTED, REJECTED.");
        }

        String currentStatus = complaint.getStatus().getLibelle();
        if ("ACCEPTED".equals(currentStatus) || "REJECTED".equals(currentStatus)) {
            throw new ConflictException("La réclamation est déjà clôturée avec le statut " + currentStatus + ".");
        }

        ComplaintStatus newStatus = statusRepository.findByLibelle(newStatusLabel)
                .orElseThrow(() -> new ResourceNotFoundException("Statut introuvable : " + newStatusLabel));

        complaint.setStatus(newStatus);
        complaint.setAssignedAdminId(authUser.userId());
        complaint.setUpdatedAt(Instant.now());

        Complaint saved = complaintRepository.save(complaint);
        eventPublisher.publishEvent(new ComplaintDomainEvent(
                RabbitConfig.ROUTING_COMPLAINT_STATUS_CHANGED,
                new ComplaintStatusChangedPayload(
                        saved.getId(),
                        saved.getReference(),
                        saved.getRequesterId(),
                        currentStatus,
                        newStatus.getLibelle(),
                        authUser.userId()
                )
        ));
        return toComplaintResponse(saved);
    }

    public ComplaintResponse assignComplaint(String complaintId, AuthUser authUser) {
        Complaint complaint = findComplaintById(complaintId);

        String currentStatus = complaint.getStatus().getLibelle();
        if ("ACCEPTED".equals(currentStatus) || "REJECTED".equals(currentStatus)) {
            throw new ConflictException("Impossible d'assigner une réclamation déjà clôturée avec le statut " + currentStatus + ".");
        }

        complaint.setAssignedAdminId(authUser.userId());
        complaint.setUpdatedAt(Instant.now());

        return toComplaintResponse(complaintRepository.save(complaint));
    }

    @Transactional(readOnly = true)
    public ComplaintStatsResponse getStats() {
        List<Complaint> all = complaintRepository.findAll();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ComplaintStatus status : statusRepository.findAll()) {
            byStatus.put(status.getLibelle(), 0L);
        }
        for (Complaint c : all) {
            if (c.getStatus() != null) {
                byStatus.merge(c.getStatus().getLibelle(), 1L, Long::sum);
            }
        }

        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (ComplaintCategory category : categoryRepository.findAll()) {
            byCategory.put(category.getLibelle(), 0L);
        }
        for (Complaint c : all) {
            if (c.getCategory() != null) {
                byCategory.merge(c.getCategory().getLibelle(), 1L, Long::sum);
            }
        }

        return new ComplaintStatsResponse(all.size(), byStatus, byCategory);
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────────

    private Complaint findComplaintById(String id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réclamation introuvable : " + id));
    }

    private ComplaintReply findReplyInComplaint(Complaint complaint, String replyId) {
        return complaint.getReplies().stream()
                .filter(r -> r.getId().equals(replyId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Réponse introuvable : " + replyId));
    }

    private void checkOwnerOrAdmin(Complaint complaint, AuthUser authUser) {
        boolean isOwner = complaint.getRequesterId().equals(authUser.userId());
        boolean isAdmin = "ADMIN".equals(authUser.role());
        if (!isOwner && !isAdmin) {
            throw new ForbiddenOperationException("Vous n'êtes pas autorisé à accéder à cette réclamation.");
        }
    }

    private String generateReference() {
        StringBuilder sb = new StringBuilder("REC-");
        for (int i = 0; i < 8; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    private ComplaintResponse toComplaintResponse(Complaint c) {
        return toComplaintResponse(c, null, null);
    }

    private ComplaintResponse toComplaintResponse(Complaint c, AuthorSummary author, Boolean authorAvailable) {
        List<ReplyResponse> replies = c.getReplies().stream()
                .map(this::toReplyResponse)
                .collect(Collectors.toList());

        return new ComplaintResponse(
                c.getId(),
                c.getReference(),
                c.getRequesterId(),
                c.getSubject(),
                c.getDescription(),
                c.getCategory() != null ? c.getCategory().getLibelle() : null,
                c.getStatus() != null ? c.getStatus().getLibelle() : null,
                c.getAssignedAdminId(),
                c.getCreatedAt(),
                c.getUpdatedAt(),
                replies,
                author,
                authorAvailable
        );
    }

    private ReplyResponse toReplyResponse(ComplaintReply r) {
        return new ReplyResponse(
                r.getId(),
                r.getSenderId(),
                r.getSenderRole(),
                r.getContent(),
                r.getCreatedAt()
        );
    }
}
