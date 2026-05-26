package com.example.hibernatedemo.repository;

import com.example.hibernatedemo.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    Optional<Book> findByTitle(String title);

    @Query("SELECT b FROM Book b")
    List<Book> findAllLazy();

    @Query("SELECT DISTINCT b FROM Book b LEFT JOIN FETCH b.reviews")
    List<Book> findAllWithReviews();
}
