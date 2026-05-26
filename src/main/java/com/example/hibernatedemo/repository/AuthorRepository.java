package com.example.hibernatedemo.repository;

import com.example.hibernatedemo.entity.Author;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AuthorRepository extends JpaRepository<Author, Long> {

    Optional<Author> findByName(String name);

    List<Author> findByCountryOrderByName(String country);

    @Query("SELECT DISTINCT a FROM Author a LEFT JOIN FETCH a.books b LEFT JOIN FETCH b.reviews WHERE a.country = :country ORDER BY a.name")
    List<Author> findByCountryWithBooksAndReviews(String country);
}
