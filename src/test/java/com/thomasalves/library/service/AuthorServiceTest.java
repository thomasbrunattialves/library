package com.thomasalves.library.service;

import com.thomasalves.library.dto.AuthorInsertDTO;
import com.thomasalves.library.entities.Author;
import com.thomasalves.library.entities.Book;
import com.thomasalves.library.repository.AuthorRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
import com.thomasalves.library.service.exception.ResourceConflictException;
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
import java.util.Optional;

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
    @Test
    void shouldReturnAuthorWhenIdExists() {

        when(authorRepository.findById(1L)).thenReturn(Optional.of(author));
        Author foundAuthor = authorService.findById(1L);

        assertSame(author, foundAuthor);
        verify(authorRepository).findById(1L);
        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldThrowExceptionWhenAuthorDoesNotExist() {

        when(authorRepository.findById(1L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            authorService.findById(1L);
        });

        assertEquals("Author not found! Id: 1", exception.getMessage());

        verify(authorRepository).findById(1L);
        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldInsertAuthorSuccessfully() {
        AuthorInsertDTO authorInsertDTO = new AuthorInsertDTO();
        authorInsertDTO.setName("Robert C. Martin");
        authorInsertDTO.setNationality("American");
        authorInsertDTO.setBirthYear(1952);
        when(authorRepository.save(any(Author.class)))
                .thenReturn(author);

        Author savedAuthor = authorService.insert(authorInsertDTO);

        verify(authorRepository).save(authorCaptor.capture());
        Author capturedAuthor = authorCaptor.getValue();

        assertSame(author, savedAuthor);
        assertNull(capturedAuthor.getId());
        assertEquals("Robert C. Martin", capturedAuthor.getName());
        assertEquals("American", capturedAuthor.getNationality());
        assertEquals(1952, capturedAuthor.getBirthYear());

        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldDeleteAuthorWhenNoBooksAreAssociated() {

        author.getBooks().clear();
        when(authorRepository.findById(1L)).thenReturn(Optional.of(author));

        authorService.delete(1L);
        verify(authorRepository).findById(1L);
        verify(authorRepository).delete(author);
        verifyNoMoreInteractions(authorRepository);
    }

    @Test
    void shouldThrowExceptionWhenAuthorHasAssociatedBooks() {
        Book book = new Book();
        book.setId(1L);
        author.getBooks().add(book);

        when(authorRepository.findById(1L)).thenReturn(Optional.of(author));

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            authorService.delete(1L);
        });

        assertEquals("Cannot delete author with associated books.", exception.getMessage());

        verify(authorRepository).findById(1L);
        verify(authorRepository, never()).delete(any(Author.class));
        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldThrowExceptionWhenDeletingNonexistentAuthor() {
        when(authorRepository.findById(1L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            authorService.delete(1L);
        });

        assertEquals("Author not found! Id: 1", exception.getMessage());

        verify(authorRepository).findById(1L);
        verify(authorRepository, never()).delete(any(Author.class));
        verifyNoMoreInteractions(authorRepository);

    }

    @Test
    void shouldUpdateAuthorSuccessfully() {
        Long id = 1L;
        AuthorInsertDTO authorInsertDTO = new AuthorInsertDTO();
        authorInsertDTO.setName("Martin Fowler");
        authorInsertDTO.setNationality("British");
        authorInsertDTO.setBirthYear(1963);

        when(authorRepository.findById(id)).thenReturn(Optional.of(author));

        authorService.update(id, authorInsertDTO);
        verify(authorRepository).save(authorCaptor.capture());
        Author updatedAuthor = authorCaptor.getValue();

        assertSame(author, updatedAuthor);
        assertEquals(id, updatedAuthor.getId());
        assertEquals("Martin Fowler", updatedAuthor.getName());
        assertEquals("British", updatedAuthor.getNationality());
        assertEquals(1963, updatedAuthor.getBirthYear());

        verify(authorRepository).findById(id);
        verifyNoMoreInteractions(authorRepository);

    }
    @Test
    void shouldThrowExceptionWhenUpdatingNonexistentAuthor() {
        Long id = 1L;
        AuthorInsertDTO authorInsertDTO = new AuthorInsertDTO();
        authorInsertDTO.setName("Martin Fowler");
        authorInsertDTO.setNationality("British");
        authorInsertDTO.setBirthYear(1963);

        when(authorRepository.findById(1L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            authorService.update(id, authorInsertDTO);
        });
        assertEquals("Author not found! Id: 1", exception.getMessage());

        verify(authorRepository).findById(id);
        verify(authorRepository, never()).save(any(Author.class));
        verifyNoMoreInteractions(authorRepository);

    }

}

