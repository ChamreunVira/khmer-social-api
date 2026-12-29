package com.kh.chamreunvira.springboot.repository;

import com.kh.chamreunvira.springboot.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface PostRepository extends JpaRepository<Post , Long> {
    List<Post> findByUserId(Long userId);
    List<Post> findAllByOrderByIdDesc(Pageable pageable);
}
