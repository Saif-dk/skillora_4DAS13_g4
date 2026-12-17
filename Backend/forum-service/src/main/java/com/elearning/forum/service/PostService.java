package com.elearning.forum.service;

import com.elearning.forum.client.PublicUserDto;
import com.elearning.forum.client.UserClient;
import com.elearning.forum.dto.*;
import com.elearning.forum.event.ForumDomainEvent;
import com.elearning.forum.event.ForumPostCreatedPayload;
import com.elearning.forum.event.ForumPostModeratedPayload;
import com.elearning.forum.exception.ConflictException;
import com.elearning.forum.exception.ForbiddenOperationException;
import com.elearning.forum.exception.ResourceNotFoundException;
import com.elearning.forum.model.ForumCategory;
import com.elearning.forum.model.Post;
import com.elearning.forum.repository.CommentRepository;
import com.elearning.forum.repository.ForumCategoryRepository;
import com.elearning.forum.repository.PostRepository;
import com.elearning.forum.security.AuthUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostService {

    private final PostRepository postRepository;
    private final ForumCategoryRepository categoryRepository;
    private final CommentRepository commentRepository;
    private final UserClient userClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Value("${services.user.check-enabled:true}")
    private boolean userCheckEnabled = true;

    public void setUserCheckEnabled(boolean userCheckEnabled) {
        this.userCheckEnabled = userCheckEnabled;
    }

    // ── Create ───────────────────────────────────────────────────────────────

    public PostResponse createPost(CreatePostRequest request, AuthUser author) {
        ForumCategory category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("ForumCategory", request.categoryId()));

        Post post = Post.builder()
                .title(request.title())
                .content(request.content())
                .categoryId(request.categoryId())
                .authorId(author.userId())
                .authorEmail(author.email())
                .authorRole(author.role())
                .hidden(false)
                .build();

        Post saved = postRepository.save(post);
        applicationEventPublisher.publishEvent(new ForumDomainEvent(
                "forum.post.created",
                new ForumPostCreatedPayload(saved.getId(), saved.getAuthorId(), saved.getCategoryId())
        ));
        return toResponse(saved, category.getName(), author.userId());
    }

    // ── List (paginated, filtered, sorted) ──────────────────────────────────

    public PageResponse<PostResponse> getPosts(
            int page, int size,
            String categoryId, String search,
            String currentUserId
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(
                Sort.Order.desc("pinned"),
                Sort.Order.desc("createdAt")
        ));

        Page<Post> postPage;
        boolean hasCategoryId = StringUtils.hasText(categoryId);
        boolean hasSearch = StringUtils.hasText(search);

        if (hasCategoryId && hasSearch) {
            postPage = postRepository.findVisibleByCategoryIdAndTitleContainingIgnoreCase(categoryId, search, pageable);
        } else if (hasCategoryId) {
            postPage = postRepository.findVisibleByCategoryId(categoryId, pageable);
        } else if (hasSearch) {
            postPage = postRepository.findVisibleByTitleContainingIgnoreCase(search, pageable);
        } else {
            postPage = postRepository.findAllVisible(pageable);
        }

        // Enrich with category names only (no N+1 user calls on list endpoints)
        List<PostResponse> content = postPage.getContent().stream()
                .map(post -> {
                    String catName = categoryRepository.findById(post.getCategoryId())
                            .map(ForumCategory::getName)
                            .orElse("Unknown");
                    return toResponse(post, catName, currentUserId);
                })
                .toList();

        return new PageResponse<>(
                content,
                postPage.getNumber(),
                postPage.getSize(),
                postPage.getTotalElements(),
                postPage.getTotalPages()
        );
    }

    // ── Get by ID ────────────────────────────────────────────────────────────

    public PostResponse getPostById(String postId, String currentUserId) {
        return getPostById(postId, currentUserId, false);
    }

    public PostResponse getPostById(String postId, AuthUser viewer) {
        return getPostById(
                postId,
                viewer != null ? viewer.userId() : null,
                viewer != null && viewer.isAdmin()
        );
    }

    private PostResponse getPostById(String postId, String currentUserId, boolean isAdmin) {
        Post post = findPostOrThrow(postId);
        if (post.isHidden() && !isAdmin) {
            throw new ResourceNotFoundException("Post", postId);
        }
        String catName = categoryRepository.findById(post.getCategoryId())
                .map(ForumCategory::getName)
                .orElse("Unknown");

        PublicUserDto author = null;
        boolean authorAvailable = false;
        if (userCheckEnabled && StringUtils.hasText(post.getAuthorId())) {
            try {
                author = userClient.getPublicUser(post.getAuthorId());
                authorAvailable = author != null;
            } catch (Exception ex) {
                log.warn("Enrichissement auteur indisponible pour postId={} authorId={} : {}",
                        postId, post.getAuthorId(), ex.getMessage());
            }
        }
        return toResponse(post, catName, currentUserId, author, authorAvailable);
    }

    // ── Update ───────────────────────────────────────────────────────────────

    public PostResponse updatePost(String postId, UpdatePostRequest request, AuthUser editor) {
        Post post = findPostOrThrow(postId);

        if (!post.getAuthorId().equals(editor.userId()) && !editor.isAdmin()) {
            throw new ForbiddenOperationException("You are not allowed to edit this post");
        }
        if (post.isLocked() && !editor.isAdmin()) {
            throw new ConflictException("This post is locked and cannot be edited");
        }

        post.setTitle(request.title());
        post.setContent(request.content());
        Post saved = postRepository.save(post);

        String catName = categoryRepository.findById(saved.getCategoryId())
                .map(ForumCategory::getName)
                .orElse("Unknown");
        return toResponse(saved, catName, editor.userId());
    }

    // ── Delete ───────────────────────────────────────────────────────────────

    public void deletePost(String postId, AuthUser deleter) {
        Post post = findPostOrThrow(postId);

        if (!post.getAuthorId().equals(deleter.userId()) && !deleter.isAdmin()) {
            throw new ForbiddenOperationException("You are not allowed to delete this post");
        }

        commentRepository.deleteAllByPostId(postId);
        postRepository.delete(post);
    }

    // ── Like (toggle) ────────────────────────────────────────────────────────

    public LikeResponse toggleLike(String postId, String userId) {
        Post post = findPostOrThrow(postId);

        boolean alreadyLiked = post.getLikedBy().contains(userId);
        if (alreadyLiked) {
            post.getLikedBy().remove(userId);
        } else {
            post.getLikedBy().add(userId);
        }
        postRepository.save(post);

        return new LikeResponse(!alreadyLiked, post.getLikedBy().size());
    }

    // ── Admin: Pin / Lock ────────────────────────────────────────────────────

    public PostResponse pinPost(String postId, boolean pinned, String adminUserId) {
        Post post = findPostOrThrow(postId);
        post.setPinned(pinned);
        Post saved = postRepository.save(post);
        applicationEventPublisher.publishEvent(new ForumDomainEvent(
                "forum.post.moderated",
                new ForumPostModeratedPayload(saved.getId(), saved.getAuthorId(), pinned ? "PIN" : "UNPIN")
        ));
        String catName = categoryRepository.findById(saved.getCategoryId())
                .map(ForumCategory::getName)
                .orElse("Unknown");
        return toResponse(saved, catName, adminUserId);
    }

    public PostResponse lockPost(String postId, boolean locked, String adminUserId) {
        Post post = findPostOrThrow(postId);
        post.setLocked(locked);
        Post saved = postRepository.save(post);
        applicationEventPublisher.publishEvent(new ForumDomainEvent(
                "forum.post.moderated",
                new ForumPostModeratedPayload(saved.getId(), saved.getAuthorId(), locked ? "LOCK" : "UNLOCK")
        ));
        String catName = categoryRepository.findById(saved.getCategoryId())
                .map(ForumCategory::getName)
                .orElse("Unknown");
        return toResponse(saved, catName, adminUserId);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    public Post findPostOrThrow(String postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", postId));
    }

    public PostResponse toResponse(Post post, String categoryName, String currentUserId) {
        return toResponse(post, categoryName, currentUserId, null, false);
    }

    private PostResponse toResponse(Post post, String categoryName, String currentUserId,
                                    PublicUserDto author, boolean authorAvailable) {
        return new PostResponse(
                post.getId(),
                post.getTitle(),
                post.getContent(),
                post.getCategoryId(),
                categoryName,
                post.getAuthorId(),
                post.getAuthorEmail(),
                post.getAuthorRole(),
                author,
                authorAvailable,
                post.isPinned(),
                post.isLocked(),
                post.getLikedBy().size(),
                currentUserId != null && post.getLikedBy().contains(currentUserId),
                post.getCommentCount(),
                post.getCreatedAt(),
                post.getUpdatedAt()
        );
    }
}
