package com.thomasalves.library.service;

import com.thomasalves.library.entities.*;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.BookStatus;
import com.thomasalves.library.entities.enums.LoanStatus;
import com.thomasalves.library.entities.enums.ReservationStatus;
import com.thomasalves.library.repository.LoanRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
import com.thomasalves.library.service.exception.ResourceConflictException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
public class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private BookCopyService bookCopyService;

    @Mock
    private UserService userService;

    @Mock
    private ReservationService reservationService;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private LoanService loanService;

    @Test
    void shouldThrowExceptionWhenUserDoesNotExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        when(userService.findById(userId))
                .thenThrow(new ObjectNotFoundException("User not found"));

        // Act & Assert
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("User not found", exception.getMessage());
        verify(userService).findById(userId);
        verifyNoInteractions(entityManager, bookCopyService, reservationService, loanRepository);

    }

    @Test
    void shouldThrowExceptionWhenBookCopyDoesNotExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        User user = new User();
        user.setId(userId);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenThrow(new ObjectNotFoundException("Book copy not found! Id: " + bookCopyId));

        // Act & Assert

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy not found! Id: " + bookCopyId, exception.getMessage());
        verify(userService).findById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verifyNoInteractions(entityManager, reservationService, loanRepository);
    }

    @Test
    void shouldThrowExceptionWhenBookIsNotActive() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        User user = new User();
        user.setId(userId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.WITHDRAWING);
        bookCopy.setBook(book);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book is not available for loan.", exception.getMessage());
        verify(userService).findById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verifyNoInteractions(entityManager, reservationService, loanRepository);
    }

    @Test
    void shouldThrowExceptionWhenBookCopyIsNotAvailable() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.CHECKED_OUT);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy is not available for loan.", exception.getMessage());
        verify(userService).findById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verifyNoInteractions(entityManager, reservationService, loanRepository);

    }

    @Test
    void shouldThrowExceptionWhenReservationConflictExists() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;
        LocalDate today = LocalDate.now();

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(reservationService.hasReservationConflict(bookCopyId, today)).thenReturn(true);
        when(reservationService.findNextPendingReservation(bookCopyId, today)).thenReturn(java.util.Optional.empty());

        // Act & Assert

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy is reserved and cannot be loaned.", exception.getMessage());
        verify(userService).findById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(reservationService).hasReservationConflict(bookCopyId, today);
        verify(reservationService).findNextPendingReservation(bookCopyId, today);
        verifyNoInteractions(entityManager, loanRepository);
    }
    @Test
    void shouldCreateLoanWhenBookCopyIsAvailableAndNoReservationsExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;
        LocalDate today = LocalDate.now();

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(reservationService.hasReservationConflict(bookCopyId, today)).thenReturn(false);
        when(reservationService.findNextPendingReservation(bookCopyId, today)).thenReturn(java.util.Optional.empty());


        // Act
        Loan loan = loanService.loan(bookCopyId, userId);

        // Assert
        assertEquals(user, loan.getUser());
        assertEquals(bookCopy, loan.getBookCopy());
        assertEquals(today, loan.getLoanDate());
        assertEquals(today.plusDays(14), loan.getDueDate());
        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus());

        verify(loanRepository).save(loan);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findById(userId);
        verify(reservationService).hasReservationConflict(bookCopyId, today);
        verify(reservationService).findNextPendingReservation(bookCopyId, today);
        verifyNoMoreInteractions(loanRepository, bookCopyService, userService, reservationService);
        verifyNoInteractions(entityManager);

    }
    @Test
    void shouldReduceLoanDueDateWhenNextReservationExists() {
        // Arrange
        LocalDate today = LocalDate.now();
        LocalDate normalDueDate = today.plusDays(14);
        LocalDate scheduledPickupDate = today.plusDays(10);
        LocalDate expectedDueDate = scheduledPickupDate.minusDays(1);

        Long bookCopyId = 1L;
        Long userId = 2L;
        Long nextReservationId = 3L;

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Reservation reservation = new Reservation();
        reservation.setId(nextReservationId);
        reservation.setScheduledPickupDate(scheduledPickupDate);
        reservation.setBookCopy(bookCopy);
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.PENDING);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(reservationService.hasReservationConflict(bookCopyId, today)).thenReturn(false);
        when(reservationService.findNextPendingReservation(bookCopyId, today)).thenReturn(Optional.of(reservation));
        when(reservationService.calculatePlannedReturnDate(normalDueDate, scheduledPickupDate.minusDays(1))).thenReturn(expectedDueDate);

        // Act

        Loan loan = loanService.loan(bookCopyId, userId);

        // Assert

        assertEquals(user, loan.getUser());
        assertEquals(bookCopy, loan.getBookCopy());
        assertEquals(today, loan.getLoanDate());
        assertEquals(expectedDueDate, loan.getDueDate());
        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus());

        verify(loanRepository).save(loan);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findById(userId);
        verify(reservationService).hasReservationConflict(bookCopyId, today);
        verify(reservationService).findNextPendingReservation(bookCopyId, today);
        verify(reservationService).calculatePlannedReturnDate(normalDueDate, scheduledPickupDate.minusDays(1));
        verifyNoMoreInteractions(loanRepository, bookCopyService, userService, reservationService);
        verifyNoInteractions(entityManager);

    }


    @Test
    void shouldThrowExceptionWhenLoanPeriodIsLessThanOneDay() {
        // Arrange
        LocalDate today = LocalDate.now();
        LocalDate normalDueDate = today.plusDays(14);
        LocalDate scheduledPickupDate = today.plusDays(1);
        LocalDate expectedDueDate = scheduledPickupDate.minusDays(1);

        Long bookCopyId = 1L;
        Long userId = 2L;
        Long nextReservationId = 3L;

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Reservation reservation = new Reservation();
        reservation.setId(nextReservationId);
        reservation.setScheduledPickupDate(scheduledPickupDate);
        reservation.setBookCopy(bookCopy);
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.PENDING);

        when(userService.findById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(reservationService.hasReservationConflict(bookCopyId, today)).thenReturn(false);
        when(reservationService.findNextPendingReservation(bookCopyId, today)).thenReturn(Optional.of(reservation));
        when(reservationService.calculatePlannedReturnDate(normalDueDate, scheduledPickupDate.minusDays(1))).thenReturn(expectedDueDate);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);

        });
        assertEquals("Loan must have at least one day before the return date.", exception.getMessage());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        verify(userService).findById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(reservationService).hasReservationConflict(bookCopyId, today);
        verify(reservationService).findNextPendingReservation(bookCopyId, today);
        verify(reservationService).calculatePlannedReturnDate(normalDueDate, scheduledPickupDate.minusDays(1));
        verifyNoInteractions(entityManager, loanRepository);
    }
    @Test
    void shouldThrowExceptionWhenLoanDoesNotExist() {
        // Arrange
        Long loanId = 1L;
        when(loanRepository.findById(loanId)).thenReturn(Optional.empty());
        // Act & Assert
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.returnLoan(loanId);
        });

        assertEquals("Loan not found with id: " + loanId, exception.getMessage());
        verify(loanRepository).findById(loanId);
        verifyNoInteractions(bookCopyService, entityManager, userService, reservationService);
        verifyNoMoreInteractions(loanRepository);

    }
    @Test
    void shouldThrowExceptionWhenBookCopyDoesNotExistDuringReturn() {
        // Arrange
        Long loanId = 1L;
        Long bookCopyId = 2L;

        Loan loan = new Loan();
        loan.setId(loanId);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        loan.setBookCopy(bookCopy);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(loan));
        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenThrow(new ObjectNotFoundException("Book copy not found! Id: " + bookCopyId));
        // Act & Assert

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.returnLoan(loanId);
        });

        assertEquals("Book copy not found! Id: " + bookCopyId, exception.getMessage());
        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verifyNoInteractions(entityManager, userService, reservationService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);

    }

    @Test
    void shouldThrowExceptionWhenLoanDoesNotExistDuringLocking() {
        // Arrange
        Long loanId = 1L;
        Long bookCopyId = 2L;

        Loan loan = new Loan();
        loan.setId(loanId);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        loan.setBookCopy(bookCopy);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(loan));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(loanRepository.findByIdForUpdate(loanId))
                .thenReturn(Optional.empty());

        // Act & Assert
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.returnLoan(loanId);
        });
        assertEquals("Loan not found with id: " + loanId, exception.getMessage());
        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(loanRepository).findByIdForUpdate(loanId);
        verifyNoInteractions(entityManager, userService, reservationService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);
    }

    @Test
    void shouldThrowExceptionWhenLoanIsNotActive() {
        // Arrange
        Long loanId = 1L;
        Long bookCopyId = 2L;

        Loan loan = new Loan();
        loan.setId(loanId);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);
        loan.setBookCopy(bookCopy);
        loan.setStatus(LoanStatus.RETURNED);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(loan));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));

        // Act & Assert

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.returnLoan(loanId);
        });

        assertEquals("Loan is not active.", exception.getMessage());
        assertEquals(LoanStatus.RETURNED, loan.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(loanRepository).findByIdForUpdate(loanId);
        verify(entityManager).refresh(loan);
        verifyNoInteractions(userService, reservationService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);
    }
    @Test
    void shouldReturnLoanSuccessfullyWhenLoanIsActive() {
        // Arrange
        Long loanId = 1L;
        Long bookCopyId = 2L;
        LocalDate today = LocalDate.now();

        Loan loan = new Loan();
        loan.setId(loanId);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.CHECKED_OUT);
        loan.setBookCopy(bookCopy);
        loan.setStatus(LoanStatus.ACTIVE);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(loan));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));

        // Act
        Loan returnedLoan = loanService.returnLoan(loanId);

        // Assert
        assertEquals(LoanStatus.RETURNED, returnedLoan.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(today, returnedLoan.getReturnDate());
        assertSame(loan, returnedLoan);

        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(loanRepository).findByIdForUpdate(loanId);
        verify(entityManager).refresh(loan);
        verify(loanRepository).save(loan);
        verifyNoInteractions(userService, reservationService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);

    }
    @Test
    void shouldThrowExceptionWhenLoanStatusChangesDuringRefresh() {
        // Arrange
        Long loanId = 1L;
        Long bookCopyId = 2L;
        Loan loan = new Loan();
        loan.setId(loanId);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.CHECKED_OUT);
        loan.setBookCopy(bookCopy);
        loan.setStatus(LoanStatus.ACTIVE);

        when(loanRepository.findById(loanId)).thenReturn(Optional.of(loan));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(loanRepository.findByIdForUpdate(loanId)).thenReturn(Optional.of(loan));

        doAnswer(invocation -> {
            loan.setStatus(LoanStatus.RETURNED);
            return null;
        }).when(entityManager).refresh(loan);

        // Act & Assert

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.returnLoan(loanId);
        });

        assertEquals("Loan is not active.", exception.getMessage());
        assertEquals(LoanStatus.RETURNED, loan.getStatus());
        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());

        verify(loanRepository,never()).save(loan);
        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(loanRepository).findByIdForUpdate(loanId);
        verify(entityManager).refresh(loan);
        verifyNoInteractions(userService, reservationService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);

    }

}
