package com.thomasalves.library.service;

import com.thomasalves.library.entities.Author;
import com.thomasalves.library.repository.AuthorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static java.util.Collections.emptyList;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
class AuthorServiceTest {

    @Mock
    private AuthorRepository authorRepository;

    @InjectMocks
    private AuthorService authorService;

    @Captor
    private ArgumentCaptor<Author> authorCaptor;

    private Author author;

    @BeforeEach
    void setUp() {
        author = new Author();
        author.setId(1L);
        author.setName("Robert C. Martin");
        author.setNationality("American");
        author.setBirthYear(1952);
    }
    @Test
    void shouldReturnAllAuthors() {
        Author author2 = new Author();
        author2.setId(2L);
        author2.setName("Martin Fowler");
        author2.setNationality("British");
        author2.setBirthYear(1963);

        when(authorRepository.findAll()).thenReturn(Arrays.asList(author, author2));

        List<Author> authors = authorService.findAll();

        assertEquals(2, authors.size());
        assertSame(author, authors.get(0));
        assertSame(author2, authors.get(1));
        verify(authorRepository).findAll();
        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldReturnEmptyListWhenNoAuthorsExist(){

        when(authorRepository.findAll()).thenReturn(emptyList());

        List<Author> authors = authorService.findAll();

        assertTrue(authors.isEmpty());
        verify(authorRepository).findAll();
        verifyNoMoreInteractions(authorRepository);
    }
}

