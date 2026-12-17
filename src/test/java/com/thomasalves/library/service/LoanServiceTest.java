package com.thomasalves.library.service;

import com.thomasalves.library.entities.*;
import com.thomasalves.library.entities.enums.*;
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
    private BookService bookService;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private LoanService loanService;

    @Test
    void shouldThrowExceptionWhenUserDoesNotExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        when(userService.findActiveUserById(userId))
                .thenThrow(new ObjectNotFoundException("User not found"));

        // Act & Assert
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("User not found", exception.getMessage());
        verify(userService).findActiveUserById(userId);
        verifyNoInteractions(entityManager, bookCopyService, reservationService, loanRepository);

    }

    @Test
    void shouldThrowExceptionWhenBookCopyDoesNotExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 2L;

        User user = new User();
        user.setId(userId);

        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenThrow(new ObjectNotFoundException("Book copy not found! Id: " + bookCopyId));

        // Act & Assert

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy not found! Id: " + bookCopyId, exception.getMessage());
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book is not available for loan.", exception.getMessage());
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy is not available for loan.", exception.getMessage());
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(reservationService.hasReservationConflict(bookCopyId, today)).thenReturn(true);
        when(reservationService.findNextPendingReservation(bookCopyId, today)).thenReturn(java.util.Optional.empty());

        // Act & Assert

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.loan(bookCopyId, userId);
        });

        assertEquals("Book copy is reserved and cannot be loaned.", exception.getMessage());
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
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
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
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
        verify(userService).findActiveUserById(userId);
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

        when(userService.findActiveUserById(userId)).thenReturn(user);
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
        verify(userService).findActiveUserById(userId);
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
        verifyNoInteractions(bookCopyService, entityManager, userService, reservationService, bookService);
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
        verifyNoInteractions(entityManager, userService, reservationService, bookService);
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
        verifyNoInteractions(entityManager, userService, reservationService, bookService);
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
        verifyNoInteractions(userService, reservationService, bookService);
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
        Book book = new Book();
        book.setStatus(BookStatus.WITHDRAWING);
        bookCopy.setBook(book);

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

        verify(bookService).finalizeWithdrawal(book);
        verifyNoMoreInteractions(bookService);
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

        verify(loanRepository, never()).save(loan);
        verify(loanRepository).findById(loanId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(loanRepository).findByIdForUpdate(loanId);
        verify(entityManager).refresh(loan);
        verifyNoInteractions(userService, reservationService, bookService);
        verifyNoMoreInteractions(loanRepository, bookCopyService);

    }

    @Test
    void shouldThrowExceptionWhenReservationDoesNotExistDuringPickup() {
        // Arrange
        Long reservationId = 1L;

        when(reservationService.findById(reservationId))
                .thenThrow(new ObjectNotFoundException("Reservation not found with id: " + reservationId));
        // Act & Assert

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            loanService.pickupReservation(reservationId);
        });

        assertEquals("Reservation not found with id: " + reservationId, exception.getMessage());
        verify(reservationService).findById(reservationId);
        verifyNoInteractions(bookCopyService, entityManager, userService, loanRepository);
        verifyNoMoreInteractions(reservationService);

    }

    @Test
    void shouldThrowExceptionWhenBookIsRemovedDuringPickup() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        Book book = new Book();
        book.setStatus(BookStatus.REMOVED);
        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId)).thenReturn(reservation);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.pickupReservation(reservationId);
        });

        assertEquals("Book is not available for pickup.", exception.getMessage());
        assertEquals(BookStatus.REMOVED, bookCopy.getBook().getStatus());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verifyNoInteractions(userService, loanRepository, bookService);
        verifyNoMoreInteractions(reservationService, bookCopyService);

    }

    @Test
    void shouldThrowExceptionWhenReservationIsNotPendingDuringPickup() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.CANCELLED);

        when(reservationService.findById(reservationId)).thenReturn(reservation);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.pickupReservation(reservationId);
        });

        assertEquals("Reservation is not pending.", exception.getMessage());
        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verifyNoInteractions(userService, loanRepository);
        verifyNoMoreInteractions(reservationService, bookCopyService);

    }

    @Test
    void shouldThrowExceptionWhenBookCopyIsNotAvailableDuringPickup() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.CHECKED_OUT);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        // Act & Assert
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        assertEquals("Book copy is not available for pickup.",
                exception.getMessage());

        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(loanRepository);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                userService
        );
    }

    @Test
    void shouldThrowExceptionWhenActiveLoanExistsDuringPickup() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);

        Loan activeLoan = new Loan();
        activeLoan.setBookCopy(bookCopy);
        activeLoan.setStatus(LoanStatus.ACTIVE);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.of(activeLoan));

        // Act & Assert
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        assertEquals("There is an active loan for this book copy.",
                exception.getMessage());

        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(LoanStatus.ACTIVE, activeLoan.getStatus());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationService).findActiveLoan(bookCopy);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(loanRepository);
        verifyNoMoreInteractions(reservationService, bookCopyService, userService);
    }

    @Test
    void shouldThrowExceptionWhenScheduledPickupDateHasPassed() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;

        LocalDate scheduledPickupDate = LocalDate.now().minusDays(1);

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);
        reservation.setScheduledPickupDate(scheduledPickupDate);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.empty());

        // Act & Assert
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        assertEquals(
                "Cannot pick up reservation. Scheduled pickup date has already passed.",
                exception.getMessage());

        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(scheduledPickupDate, reservation.getScheduledPickupDate());
        assertEquals(BookStatus.ACTIVE, bookCopy.getBook().getStatus());
        assertEquals(bookCopy, reservation.getBookCopy());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationService).findActiveLoan(bookCopy);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(loanRepository);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                userService
        );
    }

    @Test
    void shouldThrowExceptionWhenPlannedReturnDateHasExpired() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 1L;
        LocalDate today = LocalDate.now();

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(today);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.empty());

        // Act & Assert
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        assertEquals("Reservation return date has already expired.",
                exception.getMessage());

        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(today, reservation.getScheduledPickupDate());
        assertEquals(today, reservation.getPlannedReturnDate());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationService).findActiveLoan(bookCopy);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(loanRepository);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                userService
        );
    }

    @Test
    void shouldThrowExceptionWhenPickupConflictExists() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;

        LocalDate today = LocalDate.now();
        LocalDate plannedReturnDate = today.plusDays(14);

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(plannedReturnDate);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.empty());

        when(reservationService.existsPickupConflict(
                bookCopyId,
                reservationId,
                today,
                plannedReturnDate,
                ReservationStatus.PENDING))
                .thenReturn(true);

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        // Assert
        assertEquals(
                "Cannot pick up reservation. There is a conflicting reservation.",
                exception.getMessage());

        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(today, reservation.getScheduledPickupDate());
        assertEquals(plannedReturnDate, reservation.getPlannedReturnDate());
        assertNull(reservation.getActualPickupDate());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationService).findActiveLoan(bookCopy);
        verify(entityManager).refresh(reservation);

        verify(reservationService).existsPickupConflict(
                bookCopyId,
                reservationId,
                today,
                plannedReturnDate,
                ReservationStatus.PENDING);

        verifyNoInteractions(loanRepository);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                userService
        );
    }

    @Test
    void shouldPickupReservationSuccessfully() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;
        LocalDate today = LocalDate.now();
        LocalDate plannedReturnDate = today.plusDays(10);

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(plannedReturnDate);
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.empty());

        when(reservationService.existsPickupConflict(
                bookCopyId,
                reservationId,
                today,
                plannedReturnDate,
                ReservationStatus.PENDING))
                .thenReturn(false);

        // Act
        Loan loan = loanService.pickupReservation(reservationId);

        // Assert
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());
        assertEquals(today, reservation.getActualPickupDate());
        assertEquals(user, loan.getUser());
        assertEquals(bookCopy, loan.getBookCopy());
        assertEquals(plannedReturnDate, loan.getDueDate());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus());

        assertEquals(today, loan.getLoanDate());
        assertNull(loan.getReturnDate());
        assertEquals(today, reservation.getScheduledPickupDate());
        assertEquals(plannedReturnDate, reservation.getPlannedReturnDate());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationService).findActiveLoan(bookCopy);
        verify(entityManager).refresh(reservation);

        verify(reservationService).existsPickupConflict(
                bookCopyId,
                reservationId,
                today,
                plannedReturnDate,
                ReservationStatus.PENDING);

        verify(loanRepository).save(loan);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                loanRepository,
                userService
        );
    }

    @Test
    void shouldThrowExceptionWhenReservationStatusChangesDuringRefresh() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;
        LocalDate today = LocalDate.now();
        LocalDate plannedReturnDate = today.plusDays(10);

        User user = new User();
        user.setId(userId);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(plannedReturnDate);
        reservation.setUser(user);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);
        bookCopy.setAvailability(Availability.AVAILABLE);

        when(reservationService.findById(reservationId)).thenReturn(reservation);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        doAnswer(invocation -> {
            reservation.setStatus(ReservationStatus.COMPLETED);
            return null;
        }).when(entityManager).refresh(reservation);

        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            loanService.pickupReservation(reservationId);
        });

        assertEquals("Reservation is not pending.", exception.getMessage());
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(today, reservation.getScheduledPickupDate());
        assertEquals(plannedReturnDate, reservation.getPlannedReturnDate());
        assertEquals(user, reservation.getUser());
        assertEquals(bookCopy, reservation.getBookCopy());
        assertNull(reservation.getActualPickupDate());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(userService, loanRepository);
        verifyNoMoreInteractions(reservationService, bookCopyService);
    }
    @Test
    void shouldPickupReservationSuccessfullyWhenBookIsWithdrawing() {
        // Arrange
        User user = new User();
        user.setId(1L);
        user.setStatus(UserStatus.ACTIVE);

        LocalDate today = LocalDate.now();

        Book book = new Book();
        book.setStatus(BookStatus.WITHDRAWING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(1L);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Reservation reservation = new Reservation();
        reservation.setId(1L);
        reservation.setBookCopy(bookCopy);
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(today.plusDays(10));

        when(reservationService.findById(reservation.getId()))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopy.getId()))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(user.getId()))
                .thenReturn(user);

        when(reservationService.findActiveLoan(bookCopy))
                .thenReturn(Optional.empty());

        when(reservationService.existsPickupConflict(
                bookCopy.getId(),
                reservation.getId(),
                today,
                reservation.getPlannedReturnDate(),
                ReservationStatus.PENDING))
                .thenReturn(false);

        // Act
        Loan loan = loanService.pickupReservation(reservation.getId());

        // Assert
        assertSame(user, reservation.getUser());
        assertSame(bookCopy, reservation.getBookCopy());
        assertSame(book, bookCopy.getBook());
        assertSame(user, loan.getUser());
        assertSame(bookCopy, loan.getBookCopy());

        assertEquals(BookStatus.WITHDRAWING, book.getStatus());
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        assertEquals(Availability.CHECKED_OUT, bookCopy.getAvailability());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus());
        assertEquals(today, loan.getLoanDate());
        assertEquals(today, reservation.getActualPickupDate());
        assertEquals(today.plusDays(10), loan.getDueDate());

        verify(reservationService).findById(reservation.getId());
        verify(bookCopyService).findByIdForUpdate(bookCopy.getId());
        verify(userService).findActiveUserById(user.getId());
        verify(reservationService).findActiveLoan(bookCopy);

        verify(reservationService).existsPickupConflict(
                bookCopy.getId(),
                reservation.getId(),
                today,
                reservation.getPlannedReturnDate(),
                ReservationStatus.PENDING);

        verify(entityManager).refresh(reservation);
        verify(loanRepository).save(loan);

        verifyNoInteractions(bookService);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                loanRepository,
                entityManager,
                userService
        );
    }
    @Test
    void shouldThrowExceptionWhenBookIsRemovedDuringLoan() {
        Long book1 = 1L;
        Long user1 = 2L;
        User user = new User();
        user.setId(user1);
        Book book = new Book();
        book.setId(book1);
        book.setStatus(BookStatus.REMOVED);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        when(userService.findActiveUserById(user1)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(1L)).thenReturn(bookCopy);

        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.loan(1L, user1);
                });

        assertEquals("Book is not available for loan.", exception.getMessage());
        assertEquals(BookStatus.REMOVED, book.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        verify(userService).findActiveUserById(user1);
        verify(bookCopyService).findByIdForUpdate(1L);
        verifyNoInteractions(
                reservationService,
                entityManager,
                loanRepository,
                bookService
        );

        verifyNoMoreInteractions(userService, bookCopyService);

    }
    @Test
    void shouldThrowExceptionWhenUserIsDeactivatedOnLoan() {
        // Arrange
        Long userId = 1L;
        Long bookCopyId = 2L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.DEACTIVATED);

        when(userService.findActiveUserById(userId))
                .thenThrow(new ResourceConflictException("User is not active."));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.loan(bookCopyId, user.getId());
                });

        // Assert
        assertEquals("User is not active.", exception.getMessage());

        verify(userService).findActiveUserById(userId);

        verifyNoInteractions(
                bookCopyService,
                reservationService,
                loanRepository,
                entityManager,
                bookService
        );

        verifyNoMoreInteractions(userService);
    }
    @Test
    void shouldThrowExceptionWhenUserIsDeactivatedOnPickupReservation() {
        // Arrange
        Long reservationId = 1L;
        Long bookCopyId = 2L;
        Long userId = 3L;

        LocalDate today = LocalDate.now();
        LocalDate plannedReturnDate = today.plusDays(14);

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.DEACTIVATED);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        bookCopy.setAvailability(Availability.AVAILABLE);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setUser(user);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setScheduledPickupDate(today);
        reservation.setPlannedReturnDate(plannedReturnDate);

        when(reservationService.findById(reservationId))
                .thenReturn(reservation);

        when(bookCopyService.findByIdForUpdate(bookCopyId))
                .thenReturn(bookCopy);

        when(userService.findActiveUserById(userId))
                .thenThrow(new ResourceConflictException("User is not active."));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class, () -> {
                    loanService.pickupReservation(reservationId);
                });

        // Assert
        assertEquals("User is not active.", exception.getMessage());

        assertEquals(UserStatus.DEACTIVATED, user.getStatus());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());
        assertEquals(BookStatus.ACTIVE, book.getStatus());

        assertEquals(today, reservation.getScheduledPickupDate());
        assertEquals(plannedReturnDate, reservation.getPlannedReturnDate());
        assertNull(reservation.getActualPickupDate());

        verify(reservationService).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verify(userService).findActiveUserById(userId);

        verifyNoInteractions(loanRepository, bookService);

        verifyNoMoreInteractions(
                reservationService,
                bookCopyService,
                userService,
                entityManager
        );
    }



}
