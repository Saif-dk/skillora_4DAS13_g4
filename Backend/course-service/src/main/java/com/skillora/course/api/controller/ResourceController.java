package com.skillora.course.api.controller;

import com.skillora.course.api.dto.ResourceCreateRequest;
import com.skillora.course.api.dto.ResourceResponse;
import com.skillora.course.domain.enumeration.ResourceType;
import com.skillora.course.security.AuthenticatedUser;
import com.skillora.course.service.FileStorageService;
import com.skillora.course.service.ResourceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Ressources", description = "Gestion des ressources pédagogiques des cours et leçons")
public class ResourceController {

    private final ResourceService resourceService;
    private final FileStorageService fileStorageService;

    public ResourceController(ResourceService resourceService, FileStorageService fileStorageService) {
        this.resourceService = resourceService;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/courses/{courseId}/resources")
    @Operation(
            summary = "Ajouter une ressource à un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ressource créée"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<ResourceResponse> createCourseResource(
            @PathVariable("courseId") Long courseId,
            @Valid @RequestBody ResourceCreateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        ResourceCreateRequest attachedRequest = new ResourceCreateRequest(
                courseId, null, request.name(), request.type(), request.url(), request.size());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.createResource(attachedRequest, user.userId(), user.role()));
    }

    @PostMapping("/lessons/{lessonId}/resources")
    @Operation(
            summary = "Ajouter une ressource à une leçon",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ressource créée"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Leçon introuvable")
    })
    public ResponseEntity<ResourceResponse> createLessonResource(
            @PathVariable("lessonId") Long lessonId,
            @Valid @RequestBody ResourceCreateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        ResourceCreateRequest attachedRequest = new ResourceCreateRequest(
                null, lessonId, request.name(), request.type(), request.url(), request.size());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.createResource(attachedRequest, user.userId(), user.role()));
    }

    @PostMapping("/courses/{courseId}/resources/upload")
    @Operation(
            summary = "Téléverser un fichier ressource pour un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Fichier téléversé et ressource créée"),
            @ApiResponse(responseCode = "400", description = "Fichier invalide"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<ResourceResponse> uploadCourseResource(
            @PathVariable("courseId") Long courseId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "type", required = false) ResourceType type,
            @RequestParam(value = "size", required = false) String size,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(saveUpload(courseId, null, file, name, type, size, authentication));
    }

    @PostMapping("/lessons/{lessonId}/resources/upload")
    @Operation(
            summary = "Téléverser un fichier ressource pour une leçon",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Fichier téléversé et ressource créée"),
            @ApiResponse(responseCode = "400", description = "Fichier invalide"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Leçon introuvable")
    })
    public ResponseEntity<ResourceResponse> uploadLessonResource(
            @PathVariable("lessonId") Long lessonId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "type", required = false) ResourceType type,
            @RequestParam(value = "size", required = false) String size,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(saveUpload(null, lessonId, file, name, type, size, authentication));
    }

    @GetMapping("/resources/{id}")
    @Operation(summary = "Obtenir une ressource par ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ressource trouvée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Ressource introuvable")
    })
    public ResponseEntity<ResourceResponse> getResourceById(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(resourceService.getResourceById(id, user.userId(), user.role()));
    }

    @DeleteMapping("/resources/{id}")
    @Operation(
            summary = "Supprimer une ressource",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Ressource supprimée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Ressource introuvable")
    })
    public ResponseEntity<Void> deleteResource(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        resourceService.deleteResource(id, user.userId(), user.role());
        return ResponseEntity.noContent().build();
    }

    private ResourceResponse saveUpload(
            Long courseId,
            Long lessonId,
            MultipartFile file,
            String name,
            ResourceType type,
            String size,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        FileStorageService.StoredFile stored = fileStorageService.store(file);
        String resourceName = name == null || name.isBlank() ? stored.originalName() : name;
        ResourceType resourceType = type == null ? ResourceType.DOCUMENT : type;
        String sizeLabel = size == null || size.isBlank() ? stored.sizeLabel() : size;
        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/uploads/")
                .path(stored.storedName())
                .toUriString();
        ResourceCreateRequest request = new ResourceCreateRequest(
                courseId, lessonId, resourceName, resourceType, url, sizeLabel);
        return resourceService.createResource(request, user.userId(), user.role());
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new AuthenticationCredentialsNotFoundException("Authentification requise");
    }
}


