package com.example.hibernatedemo.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "book")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // FetchType.LAZY by default for @ManyToOne in JPA is EAGER. Switching to LAZY introduces
    // proxy objects that explode with LazyInitializationException outside transactions.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "published_at", nullable = false)
    private LocalDate publishedAt;

    // Lazy by default - the canonical N+1 footgun lives here.
    @OneToMany(mappedBy = "book", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Review> reviews = new ArrayList<>();

    public Book() {}

    public Book(Author author, String title, BigDecimal price, LocalDate publishedAt) {
        this.author = author;
        this.title = title;
        this.price = price;
        this.publishedAt = publishedAt;
    }

    public Long getId() { return id; }
    public Author getAuthor() { return author; }
    public String getTitle() { return title; }
    public BigDecimal getPrice() { return price; }
    public LocalDate getPublishedAt() { return publishedAt; }
    public List<Review> getReviews() { return reviews; }

    public void setPrice(BigDecimal price) { this.price = price; }
}
