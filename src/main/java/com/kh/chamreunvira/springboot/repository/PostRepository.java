package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostRepository extends JpaRepository<Post , Long> {
    List<Post> findByUserId(Long userId);
    Page<Post> findAllByOrderByIdDesc(Pageable pageable);
    Page<Post> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);
    List<Post> findByIdLessThanOrderByIdDesc(Long id, Pageable pageable);

    @Query("select p from Post p order by p.id desc")
    List<Post> findLatest(Pageable pageable);
    List<Post> findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrderByIdDesc(
            String title, String content, Pageable pageable);

    @Query("""
            select p from Post p
            where p.id < :cursor
            and (lower(p.title) like lower(concat('%', :query, '%'))
                or lower(p.content) like lower(concat('%', :query, '%')))
            order by p.id desc
            """)
    List<Post> searchFeed(@Param("cursor") Long cursor, @Param("query") String query, Pageable pageable);
}
