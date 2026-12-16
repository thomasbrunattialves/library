package com.thomasalves.library.service;

import com.thomasalves.library.dto.BookInsertDTO;
import com.thomasalves.library.entities.*;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.BookStatus;
import com.thomasalves.library.entities.enums.Category;
import com.thomasalves.library.entities.enums.ReservationStatus;
import com.thomasalves.library.repository.BookRepository;
import com.thomasalves.library.repository.BookStatusHistoryRepository;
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
    void shouldReturnTrueWhenAtLeastOneCopyIsAvailable() {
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
    void shouldAssociateAllAuthorsWhenInsertingBook() {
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

    @Test
    void shouldCreateCopiesCorrectlyWhenInsertingBook() {
        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Effective Java");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L));
        bookInsertDTO.setCategory(Category.PROGRAMMING);
        bookInsertDTO.setLanguage("English");
        bookInsertDTO.setPages(416);
        bookInsertDTO.setEdition(3);
        bookInsertDTO.setNumberOfCopies(3);
        bookInsertDTO.setCoverImageUrl("https://example.com/cover.jpg");
        bookInsertDTO.setDescription("A comprehensive guide to programming in Java.");

        when(authorService.findById(1L)).thenReturn(new Author("Joshua Bloch", "American", 1961));
        when(bookRepository.save(any(Book.class))).thenReturn(book);

        Book insertedBook = bookService.insert(bookInsertDTO);

        verify(bookRepository).save(bookCaptor.capture());

        Book capturedBook = bookCaptor.getValue();

        assertSame(book, insertedBook);
        assertEquals(3, capturedBook.getCopies().size());
        for (BookCopy copy : capturedBook.getCopies()) {
            assertEquals(Availability.AVAILABLE, copy.getAvailability());
            assertSame(capturedBook, copy.getBook());
            assertNull(copy.getShelfLocation());
        }

        verify(authorService).findById(1L);
        verifyNoMoreInteractions(bookRepository, authorService);
        verifyNoInteractions(historyRepository);

    }

    @Test
    void shouldThrowExceptionWhenAuthorDoesNotExist() {
        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Effective Java");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L, 99L));
        bookInsertDTO.setCategory(Category.PROGRAMMING);
        bookInsertDTO.setLanguage("English");
        bookInsertDTO.setPages(416);
        bookInsertDTO.setEdition(3);
        bookInsertDTO.setNumberOfCopies(3);
        bookInsertDTO.setCoverImageUrl("https://example.com/cover.jpg");
        bookInsertDTO.setDescription("A comprehensive guide to programming in Java.");

        when(authorService.findById(1L)).thenReturn(new Author("Joshua Bloch", "American", 1961));
        when(authorService.findById(99L)).thenThrow(new ObjectNotFoundException("Author not found! Id: " + 99L));

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookService.insert(bookInsertDTO);
        });

        assertEquals("Author not found! Id: " + 99L, exception.getMessage());
        verify(authorService).findById(1L);
        verify(authorService).findById(99L);
        verifyNoMoreInteractions(authorService);
        verifyNoInteractions(bookRepository, historyRepository);

    }

    @Test
    void shouldRemoveBookWhenAllCopiesAreAvailable() {
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy3 = new BookCopy();
        bookCopy3.setAvailability(Availability.AVAILABLE);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2, bookCopy3));

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.delete(1L);

        verify(historyRepository).save(historyCaptor.capture());

        BookStatusHistory capturedHistory = historyCaptor.getValue();

        assertSame(book, capturedHistory.getBook());
        assertEquals(BookStatus.ACTIVE, capturedHistory.getPreviousStatus());
        assertEquals(BookStatus.REMOVED, capturedHistory.getNewStatus());
        assertEquals(BookStatus.REMOVED, book.getStatus());
        assertEquals("Book withdrawn from circulation", capturedHistory.getReason());
        assertNotNull(capturedHistory.getChangedAt());

        verify(bookRepository).findById(1L);
        verify(bookRepository).save(book);
        verifyNoMoreInteractions(bookRepository, historyRepository);
        verifyNoInteractions(authorService);

    }

    @Test
    void shouldSetBookToWithdrawingWhenAnyCopyIsCheckedOut() {
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.CHECKED_OUT);
        BookCopy bookCopy3 = new BookCopy();
        bookCopy3.setAvailability(Availability.AVAILABLE);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2, bookCopy3));

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.delete(1L);

        verify(historyRepository).save(historyCaptor.capture());

        BookStatusHistory capturedHistory = historyCaptor.getValue();

        assertSame(book, capturedHistory.getBook());
        assertEquals(BookStatus.ACTIVE, capturedHistory.getPreviousStatus());
        assertEquals(BookStatus.WITHDRAWING, capturedHistory.getNewStatus());
        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        assertEquals("Book withdrawn from circulation", capturedHistory.getReason());
        assertNotNull(capturedHistory.getChangedAt());

        verify(bookRepository).findById(1L);
        verify(bookRepository).save(book);
        verifyNoMoreInteractions(bookRepository, historyRepository);
        verifyNoInteractions(authorService);


    }

    @Test
    void shouldRemoveBookWhenItHasNoCopies() {
        book.getCopies().clear();
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.delete(1L);

        verify(historyRepository).save(historyCaptor.capture());

        BookStatusHistory capturedHistory = historyCaptor.getValue();

        assertSame(book, capturedHistory.getBook());
        assertEquals(BookStatus.ACTIVE, capturedHistory.getPreviousStatus());
        assertEquals(BookStatus.REMOVED, capturedHistory.getNewStatus());
        assertEquals(BookStatus.REMOVED, book.getStatus());
        assertEquals("Book withdrawn from circulation", capturedHistory.getReason());
        assertNotNull(capturedHistory.getChangedAt());

        verify(bookRepository).findById(1L);
        verify(bookRepository).save(book);
        verifyNoMoreInteractions(bookRepository, historyRepository);
        verifyNoInteractions(authorService);

    }

    @Test
    void shouldThrowExceptionWhenBookIsAlreadyWithdrawing() {
        book.setStatus(BookStatus.WITHDRAWING);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            bookService.delete(1L);
        });

        assertEquals("Book is already being withdrawn or removed.", exception.getMessage());

        verify(bookRepository).findById(1L);
        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldThrowExceptionWhenBookIsAlreadyRemoved() {
        book.setStatus(BookStatus.REMOVED);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            bookService.delete(1L);
        });

        assertEquals("Book is already being withdrawn or removed.", exception.getMessage());

        verify(bookRepository).findById(1L);
        assertEquals(BookStatus.REMOVED, book.getStatus());
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);
    }

    @Test
    void shouldThrowExceptionWhenDeletingNonexistentBook() {
        when(bookRepository.findById(1L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookService.delete(1L);
        });

        assertEquals("Book not found! Id: " + 1L, exception.getMessage());

        verify(bookRepository).findById(1L);
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);

    }

    @Test
    void shouldUpdateBookSuccessfully() {

        Author author = new Author("Joshua Bloch", "American", 1961);
        when(authorService.findById(1L)).thenReturn(author);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        book.getCopies().add(bookCopy);

        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Updated Title");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L));
        bookInsertDTO.setCategory(Category.SCIENCE);
        bookInsertDTO.setLanguage("French");
        bookInsertDTO.setPages(500);
        bookInsertDTO.setEdition(2);
        bookInsertDTO.setCoverImageUrl("https://example.com/updated_cover.jpg");
        bookInsertDTO.setDescription("Updated description.");

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        bookService.update(1L, bookInsertDTO);
        verify(bookRepository).save(bookCaptor.capture());
        Book capturedBook = bookCaptor.getValue();

        assertEquals(1, capturedBook.getCopies().size());
        assertSame(bookCopy, capturedBook.getCopies().get(0));
        assertEquals("Updated Title", capturedBook.getTitle());
        assertEquals(1, capturedBook.getAuthors().size());
        assertSame(author, capturedBook.getAuthors().get(0));
        assertEquals(Category.SCIENCE, capturedBook.getCategory());
        assertEquals("French", capturedBook.getLanguage());
        assertEquals(500, capturedBook.getPages());
        assertEquals(2, capturedBook.getEdition());
        assertEquals("https://example.com/updated_cover.jpg", capturedBook.getCoverImageUrl());
        assertEquals("Updated description.", capturedBook.getDescription());
        assertSame(book, capturedBook);
        assertEquals(1L, capturedBook.getId());
        assertEquals(BookStatus.ACTIVE, capturedBook.getStatus());

        verify(authorService).findById(1L);
        verify(bookRepository).findById(1L);
        verifyNoMoreInteractions(bookRepository, authorService);
        verifyNoInteractions(historyRepository);

    }

    @Test
    void shouldThrowExceptionWhenUpdatingNonexistentBook() {
        BookInsertDTO dto = new BookInsertDTO();
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookService.update(99L, dto);
        });

        assertEquals("Book not found! Id: " + 99L, exception.getMessage());
        verify(bookRepository).findById(99L);
        verifyNoMoreInteractions(bookRepository);
        verifyNoInteractions(authorService, historyRepository);

    }

    @Test
    void shouldThrowExceptionWhenUpdatingBookWithNonexistentAuthor() {
        BookInsertDTO bookInsertDTO = new BookInsertDTO();
        bookInsertDTO.setTitle("Updated Title");
        bookInsertDTO.setAuthorIds(Arrays.asList(1L, 99L));
        bookInsertDTO.setCategory(Category.SCIENCE);
        bookInsertDTO.setLanguage("French");
        bookInsertDTO.setPages(500);
        bookInsertDTO.setEdition(2);
        bookInsertDTO.setCoverImageUrl("https://example.com/updated_cover.jpg");
        bookInsertDTO.setDescription("Updated description.");

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(authorService.findById(1L)).thenReturn(new Author("Joshua Bloch", "American", 1961));
        when(authorService.findById(99L)).thenThrow(new ObjectNotFoundException("Author not found! Id: " + 99L));

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookService.update(1L, bookInsertDTO);
        });

        assertEquals("Author not found! Id: " + 99L, exception.getMessage());
        assertEquals(BookStatus.ACTIVE, book.getStatus());
        assertEquals("Clean Code", book.getTitle());

        verify(bookRepository).findById(1L);
        verify(authorService).findById(1L);
        verify(authorService).findById(99L);
        verifyNoMoreInteractions(bookRepository, authorService);
        verifyNoInteractions(historyRepository);

    }

    @Test
    void shouldSetBookToWithdrawingWhenAnyCopyHasPendingReservation() {
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.AVAILABLE);
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);
        bookCopy2.getReservations().add(reservation);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2));

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.delete(1L);

        verify(historyRepository).save(historyCaptor.capture());

        BookStatusHistory capturedHistory = historyCaptor.getValue();

        assertSame(book, capturedHistory.getBook());
        assertEquals(BookStatus.ACTIVE, capturedHistory.getPreviousStatus());
        assertEquals(BookStatus.WITHDRAWING, capturedHistory.getNewStatus());
        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        assertEquals("Book withdrawn from circulation", capturedHistory.getReason());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertNotNull(capturedHistory.getChangedAt());

        verify(bookRepository).findById(1L);
        verify(bookRepository).save(book);
        verifyNoMoreInteractions(bookRepository, historyRepository);
        verifyNoInteractions(authorService);

    }

    @Test
    void shouldRemoveBookWhenCopiesHaveOnlyNonPendingReservations() {
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy3 = new BookCopy();
        bookCopy3.setAvailability(Availability.AVAILABLE);
        Reservation reservation1 = new Reservation();
        reservation1.setStatus(ReservationStatus.COMPLETED);
        Reservation reservation2 = new Reservation();
        reservation2.setStatus(ReservationStatus.CANCELLED);
        Reservation reservation3 = new Reservation();
        reservation3.setStatus(ReservationStatus.EXPIRED);

        bookCopy1.getReservations().add(reservation1);
        bookCopy2.getReservations().add(reservation2);
        bookCopy3.getReservations().add(reservation3);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2, bookCopy3));

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.delete(1L);

        verify(historyRepository).save(historyCaptor.capture());

        BookStatusHistory capturedHistory = historyCaptor.getValue();

        assertEquals(BookStatus.ACTIVE, capturedHistory.getPreviousStatus());
        assertEquals(BookStatus.REMOVED, capturedHistory.getNewStatus());
        assertEquals("Book withdrawn from circulation", capturedHistory.getReason());
        assertSame(book, capturedHistory.getBook());
        assertEquals(BookStatus.REMOVED, book.getStatus());

        assertEquals(ReservationStatus.COMPLETED, reservation1.getStatus());
        assertEquals(ReservationStatus.CANCELLED, reservation2.getStatus());
        assertEquals(ReservationStatus.EXPIRED, reservation3.getStatus());

        assertNotNull(capturedHistory.getChangedAt());

        verify(bookRepository).findById(1L);
        verify(bookRepository).save(book);
        verifyNoMoreInteractions(bookRepository, historyRepository);
        verifyNoInteractions(authorService);

    }
    @Test
    void shouldFinalizeWithdrawalWhenNoPendingOperationsExist() {
        book.setStatus(BookStatus.WITHDRAWING);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        book.getCopies().add(bookCopy1);

        bookService.finalizeWithdrawal(book);
        verify(historyRepository).save(historyCaptor.capture());
        BookStatusHistory history = historyCaptor.getValue();

        assertEquals(BookStatus.REMOVED, book.getStatus());

        assertSame(book, history.getBook());
        assertEquals(BookStatus.WITHDRAWING, history.getPreviousStatus());
        assertEquals(BookStatus.REMOVED, history.getNewStatus());
        assertEquals("Book withdrawal completed", history.getReason());
        assertNotNull(history.getChangedAt());
        verify(bookRepository).save(book);
        verifyNoInteractions(authorService);
        verifyNoMoreInteractions(bookRepository, historyRepository);

    }
    @Test
    void shouldNotFinalizeWithdrawalWhenAnyCopyIsCheckedOut() {
        book.setStatus(BookStatus.WITHDRAWING);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.CHECKED_OUT);
        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2));

        bookService.finalizeWithdrawal(book);

        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        verifyNoInteractions(bookRepository, historyRepository, authorService);
    }
    @Test
    void shouldNotFinalizeWithdrawalWhenAnyCopyHasPendingReservation() {
        book.setStatus(BookStatus.WITHDRAWING);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        BookCopy bookCopy2 = new BookCopy();
        bookCopy2.setAvailability(Availability.AVAILABLE);
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);
        bookCopy2.getReservations().add(reservation);

        book.getCopies().addAll(Arrays.asList(bookCopy1, bookCopy2));

        bookService.finalizeWithdrawal(book);

        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        verifyNoInteractions(bookRepository, historyRepository, authorService);

    }
    @Test
    void shouldNotFinalizeWithdrawalWhenBookIsActive() {
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        book.getCopies().add(bookCopy1);

        bookService.finalizeWithdrawal(book);

        assertEquals(BookStatus.ACTIVE, book.getStatus());
        verifyNoInteractions(bookRepository, historyRepository, authorService);

    }
    @Test
    void shouldNotFinalizeWithdrawalWhenBookIsAlreadyRemoved() {
        book.setStatus(BookStatus.REMOVED);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        book.getCopies().add(bookCopy1);

        bookService.finalizeWithdrawal(book);

        assertEquals(BookStatus.REMOVED, book.getStatus());
        verifyNoInteractions(bookRepository, historyRepository, authorService);

    }
    @Test
    void shouldReturnFalseWhenBookIsWithdrawing() {
        book.setStatus(BookStatus.WITHDRAWING);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        book.getCopies().add(bookCopy1);

        boolean hasPendingOperations = bookService.checkAvailability(book);

        assertFalse(hasPendingOperations);
        verifyNoInteractions(bookRepository, historyRepository, authorService);

    }
    @Test
    void shouldReturnFalseWhenBookIsRemoved() {
        book.setStatus(BookStatus.REMOVED);
        BookCopy bookCopy1 = new BookCopy();
        bookCopy1.setAvailability(Availability.AVAILABLE);
        book.getCopies().add(bookCopy1);

        boolean hasPendingOperations = bookService.checkAvailability(book);

        assertFalse(hasPendingOperations);
        verifyNoInteractions(bookRepository, historyRepository, authorService);

    }


}

