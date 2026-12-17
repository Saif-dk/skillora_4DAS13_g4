package com.elearning.forum.service;

import com.elearning.forum.client.PublicUserDto;
import com.elearning.forum.client.UserClient;
import com.elearning.forum.dto.CreatePostRequest;
import com.elearning.forum.dto.PostResponse;
import com.elearning.forum.event.ForumDomainEvent;
import com.elearning.forum.model.ForumCategory;
import com.elearning.forum.model.Post;
import com.elearning.forum.repository.CommentRepository;
import com.elearning.forum.repository.ForumCategoryRepository;
import com.elearning.forum.repository.PostRepository;
import com.elearning.forum.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostRepository postRepository;
    @Mock
    private ForumCategoryRepository categoryRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private UserClient userClient;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private PostService postService;

    @BeforeEach
    void setUp() {
        postService = new PostService(
                postRepository, categoryRepository, commentRepository, userClient, applicationEventPublisher);
        postService.setUserCheckEnabled(true);
    }

    @Test
    void getPostById_enrichesAuthorWhenUserServiceAvailable() {
        Post post = Post.builder().id("p1").title("T").content("C").categoryId("cat1").authorId("u1").build();
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));
        when(categoryRepository.findById("cat1")).thenReturn(Optional.of(ForumCategory.builder().id("cat1").name("Cat").build()));
        when(userClient.getPublicUser("u1")).thenReturn(new PublicUserDto("u1", "Yassine B.", "STUDENT"));

        PostResponse res = postService.getPostById("p1", new AuthUser("u2", "x@y.com", "STUDENT"));

        assertThat(res.authorAvailable()).isTrue();
        assertThat(res.author()).isEqualTo(new PublicUserDto("u1", "Yassine B.", "STUDENT"));
    }

    @Test
    void getPostById_returnsDegraded200WhenUserServiceUnavailable() {
        Post post = Post.builder().id("p1").title("T").content("C").categoryId("cat1").authorId("u1").build();
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));
        when(categoryRepository.findById("cat1")).thenReturn(Optional.empty());
        when(userClient.getPublicUser("u1")).thenThrow(new RuntimeException("connection refused"));

        PostResponse res = postService.getPostById("p1", new AuthUser("u2", "x@y.com", "STUDENT"));

        assertThat(res.authorAvailable()).isFalse();
        assertThat(res.author()).isNull();
    }

    @Test
    void getPosts_doesNotEnrichAuthorsInLists() {
        Post post = Post.builder().id("p1").title("T").content("C").categoryId("cat1").authorId("u1").build();
        when(postRepository.findAllVisible(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(post)));
        when(categoryRepository.findById("cat1")).thenReturn(Optional.empty());

        var page = postService.getPosts(0, 10, null, null, "u2");

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).authorAvailable()).isFalse();
        verifyNoInteractions(userClient);
    }

    @Test
    void createAndModeratePosts_publishDomainEvents() {
        when(categoryRepository.findById("cat1")).thenReturn(Optional.of(ForumCategory.builder().id("cat1").name("Cat").build()));
        when(postRepository.save(any(Post.class))).thenAnswer(inv -> {
            Post p = inv.getArgument(0);
            p.setId("p1");
            return p;
        });

        postService.createPost(new CreatePostRequest("T", "C", "cat1"), new AuthUser("u1", "a@b.com", "STUDENT"));
        ArgumentCaptor<ForumDomainEvent> createdCaptor = ArgumentCaptor.forClass(ForumDomainEvent.class);
        verify(applicationEventPublisher).publishEvent(createdCaptor.capture());
        assertThat(createdCaptor.getValue().routingKey()).isEqualTo("forum.post.created");

        Post saved = Post.builder().id("p1").title("T").content("C").categoryId("cat1").authorId("u1").build();
        when(postRepository.findById("p1")).thenReturn(Optional.of(saved));
        postService.lockPost("p1", true, "admin-1");
        ArgumentCaptor<ForumDomainEvent> modCaptor = ArgumentCaptor.forClass(ForumDomainEvent.class);
        verify(applicationEventPublisher, org.mockito.Mockito.times(2)).publishEvent(modCaptor.capture());
        assertThat(modCaptor.getAllValues().get(1).routingKey()).isEqualTo("forum.post.moderated");
    }
}
