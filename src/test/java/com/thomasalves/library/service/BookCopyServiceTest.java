package com.thomasalves.library.service;

import com.thomasalves.library.dto.BookCopyInsertDTO;
import com.thomasalves.library.dto.BookCopyUpdateDTO;
import com.thomasalves.library.entities.Book;
import com.thomasalves.library.entities.BookCopy;
import com.thomasalves.library.entities.Loan;
import com.thomasalves.library.entities.Reservation;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.BookStatus;
import com.thomasalves.library.entities.enums.LoanStatus;
import com.thomasalves.library.entities.enums.ReservationStatus;
import com.thomasalves.library.repository.BookCopyRepository;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookCopyServiceTest {

    @Mock
    private BookCopyRepository bookCopyRepository;

    @Mock
    private BookService bookService;

    @InjectMocks
    private BookCopyService bookCopyService;

    @Captor
    private ArgumentCaptor<BookCopy> bookCopyCaptor;

    private Book book;
    private BookCopy bookCopy;

    @BeforeEach
    void setUp() {
        book = new Book();
        book.setId(1L);
        book.setStatus(BookStatus.ACTIVE);

        bookCopy = new BookCopy();
        bookCopy.setId(2L);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);
        bookCopy.setShelfLocation("A01");
    }

    @Test
    void shouldReturnAllBookCopies() {
        // Arrange
        BookCopy secondBookCopy = new BookCopy();
        secondBookCopy.setId(3L);
        secondBookCopy.setBook(book);
        secondBookCopy.setShelfLocation("A02");
        secondBookCopy.setAvailability(Availability.AVAILABLE);

        List<BookCopy> bookCopies = List.of(bookCopy, secondBookCopy);
        when(bookCopyRepository.findAll()).thenReturn(bookCopies);
        // Act

        List<BookCopy> result = bookCopyService.findAll();
        // Assert
        assertEquals(bookCopies, result);
        assertEquals(2, result.size());

        verify(bookCopyRepository).findAll();
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldReturnEmptyListWhenNoBookCopiesExist() {
        // Arrange
        when(bookCopyRepository.findAll()).thenReturn(List.of());
        // Act
        List<BookCopy> result = bookCopyService.findAll();

        // Assert
        assertTrue(result.isEmpty());
        verify(bookCopyRepository).findAll();
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldReturnBookCopyWhenIdExists() {
        //Arrange
        when(bookCopyRepository.findById(2L)).thenReturn(Optional.of(bookCopy));
        //Act
        BookCopy result = bookCopyService.findById(2L);
        //Assert
        assertSame(bookCopy, result);
        verify(bookCopyRepository).findById(2L);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldThrowExceptionWhenBookCopyDoesNotExist() {
        // Arrange
        when(bookCopyRepository.findById(99L)).thenReturn(Optional.empty());
        // Act
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookCopyService.findById(99L);
        });
        // Assert
        assertEquals("Book copy not found! Id: 99", exception.getMessage());
        verify(bookCopyRepository).findById(99L);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldInsertBookCopySuccessfully() {

        // Arrange
        BookCopyInsertDTO dto = new BookCopyInsertDTO();
        dto.setBookId(1L);
        dto.setShelfLocation("B05");

        when(bookService.findBookById(1L)).thenReturn(book);

        when(bookCopyRepository.save(any(BookCopy.class)))
                .thenReturn(bookCopy);

        // Act
        BookCopy result = bookCopyService.insert(dto);

        // Assert
        verify(bookCopyRepository).save(bookCopyCaptor.capture());

        BookCopy capturedBookCopy = bookCopyCaptor.getValue();

        assertSame(book, capturedBookCopy.getBook());
        assertEquals("B05", capturedBookCopy.getShelfLocation());
        assertEquals(Availability.AVAILABLE,
                capturedBookCopy.getAvailability());

        assertSame(bookCopy, result);

        verify(bookService).findBookById(1L);
        verifyNoMoreInteractions(bookCopyRepository, bookService);
    }
    @Test
    void shouldThrowExceptionWhenBookDoesNotExistDuringInsert(){
        //Arrange
        BookCopyInsertDTO dto = new BookCopyInsertDTO();
        dto.setBookId(1L);
        dto.setShelfLocation("B05");

        when(bookService.findBookById(1L)).thenThrow(new ObjectNotFoundException("Book not found! Id: 1"));
        //Act and Assert

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookCopyService.insert(dto);
        });

        assertEquals("Book not found! Id: 1", exception.getMessage());
        verify(bookService).findBookById(1L);
        verifyNoMoreInteractions(bookService);
        verifyNoInteractions(bookCopyRepository);

    }
    @Test
    void shouldDeleteBookCopySuccessfully() {
        // Arrange
        Long bookCopyId = 2L;
        when(bookCopyRepository.findByIdForUpdate(bookCopyId)).thenReturn(Optional.of(bookCopy));

        bookCopyService.delete(bookCopyId);
        verify(bookCopyRepository).findByIdForUpdate(bookCopyId);
        verify(bookCopyRepository).delete(bookCopy);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);

    }

    @Test
    void shouldThrowExceptionWhenDeletingNonexistentBookCopy(){
        Long bookCopyId = 99L;
        when(bookCopyRepository.findByIdForUpdate(bookCopyId)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookCopyService.delete(bookCopyId);
        });

        assertEquals("Book copy not found! Id: 99", exception.getMessage());
        verify(bookCopyRepository).findByIdForUpdate(bookCopyId);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }
    @Test
    void shouldUpdateBookCopySuccessfully(){
        BookCopyUpdateDTO bookCopyUpdateDTO = new BookCopyUpdateDTO();
        bookCopyUpdateDTO.setShelfLocation("B06");

        when(bookCopyRepository.findById(2L)).thenReturn(Optional.of(bookCopy));

        bookCopyService.update(2L, bookCopyUpdateDTO);

        assertEquals("B06", bookCopy.getShelfLocation());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());

        assertSame(book, bookCopy.getBook());

        verify(bookCopyRepository).findById(2L);
        verify(bookCopyRepository).save(bookCopy);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }
    @Test
    void shouldThrowExceptionWhenUpdatingNonexistentBookCopy(){
        BookCopyUpdateDTO bookCopyUpdateDTO = new BookCopyUpdateDTO();
        bookCopyUpdateDTO.setShelfLocation("B06");

        when(bookCopyRepository.findById(2L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookCopyService.update(2L, bookCopyUpdateDTO);
        });

        assertEquals("Book copy not found! Id: 2", exception.getMessage());
        verify(bookCopyRepository).findById(2L);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }
    @Test
    void shouldReturnBookCopyWhenIdExistsForUpdate(){
        //Arrange
        when(bookCopyRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(bookCopy));
        //Act
        BookCopy result = bookCopyService.findByIdForUpdate(2L);
        //Assert
        assertSame(bookCopy, result);
        verify(bookCopyRepository).findByIdForUpdate(2L);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }
    @Test
    void shouldThrowExceptionWhenBookCopyDoesNotExistForUpdate(){
        when(bookCopyRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            bookCopyService.findByIdForUpdate(99L);
        });

        assertEquals("Book copy not found! Id: 99", exception.getMessage());
        verify(bookCopyRepository).findByIdForUpdate(99L);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldThrowExceptionWhenDeletingBookCopyWithActiveLoan(){
        // Arrange
        Long bookCopyId = 2L;
        Loan loan = new Loan();
        loan.setStatus(LoanStatus.ACTIVE);

        bookCopy.getLoans().add(loan);
        when(bookCopyRepository.findByIdForUpdate(bookCopyId)).thenReturn(Optional.of(bookCopy));

        // Act and Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            bookCopyService.delete(bookCopyId);
        });

        assertEquals("Cannot delete book copy with active loans or pending reservations.", exception.getMessage());
        verify(bookCopyRepository).findByIdForUpdate(bookCopyId);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldThrowExceptionWhenDeletingBookCopyWithPendingReservation(){
        // Arrange
        Long bookCopyId = 2L;
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);

        bookCopy.getReservations().add(reservation);
        when(bookCopyRepository.findByIdForUpdate(bookCopyId)).thenReturn(Optional.of(bookCopy));

        // Act and Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            bookCopyService.delete(bookCopyId);
        });

        assertEquals("Cannot delete book copy with active loans or pending reservations.", exception.getMessage());
        verify(bookCopyRepository).findByIdForUpdate(bookCopyId);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }

    @Test
    void shouldThrowExceptionWhenDeletingBookCopyWithActiveLoanAndPendingReservation(){
        // Arrange
        Long bookCopyId = 2L;
        Loan loan = new Loan();
        loan.setStatus(LoanStatus.ACTIVE);
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);

        bookCopy.getLoans().add(loan);
        bookCopy.getReservations().add(reservation);
        when(bookCopyRepository.findByIdForUpdate(bookCopyId)).thenReturn(Optional.of(bookCopy));

        // Act and Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            bookCopyService.delete(bookCopyId);
        });

        assertEquals("Cannot delete book copy with active loans or pending reservations.", exception.getMessage());
        verify(bookCopyRepository).findByIdForUpdate(bookCopyId);
        verifyNoMoreInteractions(bookCopyRepository);
        verifyNoInteractions(bookService);
    }



}

