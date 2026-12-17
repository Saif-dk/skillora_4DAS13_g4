package com.elearning.forum.repository;

import com.elearning.forum.model.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface PostRepository extends MongoRepository<Post, String> {

    List<Post> findByAuthorId(String authorId);

    Page<Post> findByCategoryId(String categoryId, Pageable pageable);

    @Query("{'hidden': {$ne: true}}")
    Page<Post> findAllVisible(Pageable pageable);

    @Query("{'categoryId': ?0, 'hidden': {$ne: true}}")
    Page<Post> findVisibleByCategoryId(String categoryId, Pageable pageable);

    @Query("{'title': {$regex: ?0, $options: 'i'}}")
    Page<Post> findByTitleContainingIgnoreCase(String search, Pageable pageable);

    @Query("{'title': {$regex: ?0, $options: 'i'}, 'hidden': {$ne: true}}")
    Page<Post> findVisibleByTitleContainingIgnoreCase(String search, Pageable pageable);

    @Query("{'categoryId': ?0, 'title': {$regex: ?1, $options: 'i'}}")
    Page<Post> findByCategoryIdAndTitleContainingIgnoreCase(String categoryId, String search, Pageable pageable);

    @Query("{'categoryId': ?0, 'title': {$regex: ?1, $options: 'i'}, 'hidden': {$ne: true}}")
    Page<Post> findVisibleByCategoryIdAndTitleContainingIgnoreCase(String categoryId, String search, Pageable pageable);

    void deleteAllByCategoryId(String categoryId);
}
