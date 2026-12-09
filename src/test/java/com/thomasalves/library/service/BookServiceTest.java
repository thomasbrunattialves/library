package com.thomasalves.library.service;

import com.thomasalves.library.dto.BookInsertDTO;
import com.thomasalves.library.entities.Author;
import com.thomasalves.library.entities.Book;
import com.thomasalves.library.entities.BookCopy;
import com.thomasalves.library.entities.BookStatusHistory;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.BookStatus;
import com.thomasalves.library.entities.enums.Category;
import com.thomasalves.library.repository.BookRepository;
import com.thomasalves.library.repository.BookStatusHistoryRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private AuthorService authorService;

    @Mock
    private BookStatusHistoryRepository historyRepository;

    @InjectMocks
    private BookService bookService;

    @Captor
    private ArgumentCaptor<Book> bookCaptor;

    @Captor
    private ArgumentCaptor<BookStatusHistory> historyCaptor;

    private Book book;

    @BeforeEach
    void setUp() {
        book = new Book();
        book.setId(1L);
        book.setTitle("Clean Code");
        book.setStatus(BookStatus.ACTIVE);
    }

    @Test
    void shouldReturnAllBooks() {
        Book book1 = new Book();
        book1.setId(2L);
        book1.setTitle("The Pragmatic Programmer");
        book1.setStatus(BookStatus.ACTIVE);
        List<Book> expectedBooks = Arrays.asList(book, book1);

        when(bookRepository.findAll()).thenReturn(expectedBooks);

        List<Book> books = bookService.findAll();

        assertSame(expectedBooks, books);
        assertEquals(2, books.size());

        verify(bookRepository).findAll();
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldReturnEmptyListWhenNoBooksExist() {

        when(bookRepository.findAll()).thenReturn(List.of());

        List<Book> books = bookService.findAll();

        assertTrue(books.isEmpty());
        verify(bookRepository).findAll();
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldReturnBookWhenIdExists() {
        when(bookRepository.findById(1L))
                .thenReturn(Optional.of(book));

        Book foundBook = bookService.findBookById(1L);

        assertSame(book, foundBook);
        verify(bookRepository).findById(1L);
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldThrowExceptionWhenBookDoesNotExist() {

        when(bookRepository.findById(1L))
                .thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookService.findBookById(1L);
        });

        assertEquals("Book not found! Id: 1", exception.getMessage());

        verify(bookRepository).findById(1L);
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldReturnTrueWhenBookHasAvailableCopy() {
        BookCopy availableCopy = new BookCopy();
        availableCopy.setAvailability(Availability.AVAILABLE);

        book.getCopies().add(availableCopy);

        boolean isAvailable = bookService.checkAvailability(book);

        assertTrue(isAvailable);
        verifyNoInteractions(bookRepository, authorService, historyRepository);

    }

    @Test
    void shouldReturnFalseWhenNoCopiesAreAvailable() {

        BookCopy unavailableCopy = new BookCopy();
        unavailableCopy.setAvailability(Availability.CHECKED_OUT);

        book.getCopies().add(unavailableCopy);

        boolean isAvailable = bookService.checkAvailability(book);
        assertFalse(isAvailable);

        verifyNoInteractions(bookRepository, authorService, historyRepository);

    }

    @Test
    void shouldReturnFalseWhenBookHasNoCopies() {

        book.getCopies().clear();
        boolean isAvailable = bookService.checkAvailability(book);
        assertFalse(isAvailable);
        verifyNoInteractions(bookRepository, authorService, historyRepository);
    }
    @Test
    void shouldReturnTrueWhenAtLeastOneCopyIsAvailable(){
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.CHECKED_OUT);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.CHECKED_OUT);
        BookCopy bookCopy3 = new BookCopy();
        bookCopy3.setAvailability(Availability.AVAILABLE);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2, bookCopy3));

        boolean isAvailable = bookService.checkAvailability(book);
        assertTrue(isAvailable);
        verifyNoInteractions(bookRepository, authorService, historyRepository);

    }
    @Test
    void shouldInsertBookSuccessfully() {

        // Arrange
        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Effective Java");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L, 2L));
        bookInsertDTO.setCategory(Category.PROGRAMMING);
        bookInsertDTO.setLanguage("English");
        bookInsertDTO.setPages(416);
        bookInsertDTO.setEdition(3);
        bookInsertDTO.setNumberOfCopies(5);
        bookInsertDTO.setCoverImageUrl("https://example.com/cover.jpg");
        bookInsertDTO.setDescription("A comprehensive guide to programming in Java.");

        when(authorService.findById(1L))
                .thenReturn(new Author("Joshua Bloch", "American", 1961));

        when(authorService.findById(2L))
                .thenReturn(new Author("James Gosling", "Canadian", 1955));

        when(bookRepository.save(any(Book.class)))
                .thenReturn(book);

        // Act
        Book insertedBook = bookService.insert(bookInsertDTO);

        // Assert - captura do objeto
        verify(bookRepository).save(bookCaptor.capture());

        Book capturedBook = bookCaptor.getValue();

        // Validação dos atributos
        assertEquals("Effective Java", capturedBook.getTitle());
        assertEquals(2, capturedBook.getAuthors().size());
        assertEquals(Category.PROGRAMMING, capturedBook.getCategory());
        assertEquals("English", capturedBook.getLanguage());
        assertEquals(416, capturedBook.getPages());
        assertEquals(3, capturedBook.getEdition());
        assertEquals(5, capturedBook.getCopies().size());

        assertEquals("Joshua Bloch", capturedBook.getAuthors().get(0).getName());
        assertEquals("James Gosling", capturedBook.getAuthors().get(1).getName());

        assertEquals(bookInsertDTO.getCoverImageUrl(), capturedBook.getCoverImageUrl());
        assertEquals(bookInsertDTO.getDescription(), capturedBook.getDescription());

        // Validação do retorno
        assertSame(book, insertedBook);

        // Verificação das interações
        verify(authorService).findById(1L);
        verify(authorService).findById(2L);

        verifyNoInteractions(historyRepository);
        verifyNoMoreInteractions(bookRepository, authorService);
    }
    @Test
    void shouldAssociateAllAuthorsWhenInsertingBook(){
        Author author1 = new Author("Joshua Bloch", "American", 1961);
        Author author2 = new Author("James Gosling", "Canadian", 1955);
        Author author3 = new Author("Robert Martin", "American", 1952);

        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Effective Java");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L, 2L, 3L));
        bookInsertDTO.setCategory(Category.PROGRAMMING);
        bookInsertDTO.setLanguage("English");
        bookInsertDTO.setPages(416);
        bookInsertDTO.setEdition(3);
        bookInsertDTO.setNumberOfCopies(5);
        bookInsertDTO.setCoverImageUrl("https://example.com/cover.jpg");
        bookInsertDTO.setDescription("A comprehensive guide to programming in Java.");

        when(authorService.findById(1L)).thenReturn(author1);
        when(authorService.findById(2L)).thenReturn(author2);
        when(authorService.findById(3L)).thenReturn(author3);
        when(bookRepository.save(any(Book.class)))
                .thenReturn(book);

        Book insertedBook = bookService.insert(bookInsertDTO);

        verify(bookRepository).save(bookCaptor.capture());

        Book capturedBook = bookCaptor.getValue();

        assertSame(book, insertedBook);

        assertEquals(3, capturedBook.getAuthors().size());

        assertSame(author1, capturedBook.getAuthors().get(0));
        assertSame(author2, capturedBook.getAuthors().get(1));
        assertSame(author3, capturedBook.getAuthors().get(2));

        verify(authorService).findById(1L);
        verify(authorService).findById(2L);
        verify(authorService).findById(3L);
        verifyNoInteractions(historyRepository);
        verifyNoMoreInteractions(bookRepository, authorService);

    }



}

