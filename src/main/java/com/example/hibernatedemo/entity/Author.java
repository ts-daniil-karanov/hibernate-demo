package com.example.hibernatedemo.entity;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Hibernate entity for the {@code author} table.
 *
 * <p>Note the cost of "object-first" modeling:
 * <ul>
 *   <li>Every column needs an annotation guess.</li>
 *   <li>Wrong type or wrong name silently drifts from the DB schema.</li>
 *   <li>The {@code books} relation triggers lazy loading by default &mdash; behavior depends on
 *       transaction scope, not on the type system.</li>
 * </ul>
 */
@Entity
@Table(name = "author")
public class Author {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "country", nullable = false, length = 2)
    private String country;

    @OneToMany(mappedBy = "author", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Book> books = new ArrayList<>();

    public Author() {}

    public Author(String name, String country) {
        this.name = name;
        this.country = country;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCountry() { return country; }
    public List<Book> getBooks() { return books; }

    public void setName(String name) { this.name = name; }
    public void setCountry(String country) { this.country = country; }
}
