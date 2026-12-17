package com.thomasalves.library.service;

import com.thomasalves.library.entities.*;
import com.thomasalves.library.entities.enums.*;
import com.thomasalves.library.repository.ReservationRepository;
import com.thomasalves.library.service.exception.InvalidScheduledPickupDateException;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
import com.thomasalves.library.service.exception.ResourceConflictException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private BookCopyService bookCopyService;

    @Mock
    private UserService userService;

    @Mock
    private BookService bookService;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private ReservationService service;


    @Test
    void shouldReturnNextReservationLimitWhenItIsEarlier() {
        //Arrange
        LocalDate normalDueDate = LocalDate.of(2026, 11, 24);
        LocalDate earlierDueDate = LocalDate.of(2026, 11, 20);

        //Act
        LocalDate outcome = service.calculatePlannedReturnDate(normalDueDate, earlierDueDate);

        //Assert
        assertEquals(earlierDueDate, outcome);

    }

    @Test
    void shouldReturnNormalDueDateWhenItIsEarlier() {
        //Arrange
        LocalDate normalDueDate = LocalDate.of(2026, 11, 20);
        LocalDate earlierDueDate = LocalDate.of(2026, 11, 25);

        //Act
        LocalDate outcome = service.calculatePlannedReturnDate(normalDueDate, earlierDueDate);

        //Assert
        assertEquals(normalDueDate, outcome);

    }

    @Test
    void shouldThrowExceptionWhenNormalDueDateIsNull() {
        //Arrange
        LocalDate earlierDueDate = LocalDate.of(2026, 11, 25);
        LocalDate normalDueDate = null;

        //Act & Assert
        InvalidScheduledPickupDateException exception = assertThrows(InvalidScheduledPickupDateException.class, () -> {
            service.calculatePlannedReturnDate(normalDueDate, earlierDueDate);
        });

        //Assert
        assertEquals("Cannot calculate planned return date due to null values.", exception.getMessage());

    }

    @Test
    void shouldThrowExceptionWhenNextReservationLimitDateIsNull() {
        //Arrange
        LocalDate earlierDueDate = null;
        LocalDate normalDueDate = LocalDate.of(2026, 11, 25);

        //Act & Assert
        InvalidScheduledPickupDateException exception = assertThrows(InvalidScheduledPickupDateException.class, () -> {
            service.calculatePlannedReturnDate(normalDueDate, earlierDueDate);
        });

        //Assert
        assertEquals("Cannot calculate planned return date due to null values.", exception.getMessage());

    }

    @Test
    void shouldReturnReservationWhenIdExists() {
        // Arrange
        Long reservationId = 1L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(reservation));
        // Act
        Reservation foundReservation = service.findById(reservationId);

        // Assert
        assertEquals(reservation, foundReservation);
        verify(reservationRepository).findById(reservationId);

    }

    @Test
    void shouldThrowExceptionWhenReservationIdDoesNotExist() {
        // Arrange
        Long reservationId = 1L;
        when(reservationRepository.findById(reservationId)).thenReturn(Optional.empty());

        // Act & Assert
        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> service.findById(reservationId));

        assertEquals("Reservation not found with id: " + reservationId, exception.getMessage());
        verify(reservationRepository).findById(reservationId);
    }

    @Test
    void shouldThrowExceptionWhenBookIsWithdrawing() {
        // Arrange
        Long userId = 1L;
        Long bookCopyId = 1L;

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        when(userService.findActiveUserById(userId)).thenReturn(user);
        book.setStatus(BookStatus.WITHDRAWING);
        bookCopy.setBook(book);

        LocalDate scheduledPickupDate = LocalDate.now().plusDays(1);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        //Act
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.reservation(userId, bookCopyId, scheduledPickupDate);
        });

        //Assert
        assertEquals("Book is not available for reservation.", exception.getMessage());
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        assertEquals(BookStatus.WITHDRAWING, book.getStatus());

        verifyNoInteractions(
                reservationRepository,
                entityManager,
                bookService
        );

        verifyNoMoreInteractions(bookCopyService, userService);
    }

    @Test
    void shouldThrowExceptionWhenReservationConflictExists() {
        // Arrange
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(1);

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);

        when(reservationRepository.existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING)).thenReturn(true);


        // Act & Assert
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.reservation(userId, bookCopyId, scheduledPickupDate);
        });

        //Assert
        assertEquals("Book copy is unavailable for the selected date.", exception.getMessage());

        verify(reservationRepository).existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING);
        verify(reservationRepository, never()).save(any());

    }

    @Test
    void shouldThrowExceptionWhenScheduledPickupDateIsBeforeDueDate() {
        // Arrange
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(1);
        LocalDate dueDate = scheduledPickupDate.plusDays(1);

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);

        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setBookCopy(bookCopy);
        activeLoan.setStatus(LoanStatus.ACTIVE);

        bookCopy.getLoans().add(activeLoan);


        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(reservationRepository.existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING)).thenReturn(false);

        // Act & Assert
        InvalidScheduledPickupDateException exception = assertThrows(InvalidScheduledPickupDateException.class, () -> {
            service.reservation(userId, bookCopyId, scheduledPickupDate);
        });

        // Assert
        assertEquals("Scheduled pickup date cannot be before the due date.", exception.getMessage());
        verify(reservationRepository, never()).save(any());
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationRepository).existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING);

    }

    @Test
    void shouldThrowExceptionWhenScheduledPickupDateIsEqualToDueDate() {
        // Arrange
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(1);
        LocalDate dueDate = scheduledPickupDate; // Same as scheduled pickup date
        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);

        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setBookCopy(bookCopy);
        activeLoan.setStatus(LoanStatus.ACTIVE);

        bookCopy.getLoans().add(activeLoan);


        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(reservationRepository.existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING)).thenReturn(false);

        // Act & Assert
        InvalidScheduledPickupDateException exception = assertThrows(InvalidScheduledPickupDateException.class, () -> {
            service.reservation(userId, bookCopyId, scheduledPickupDate);
        });

        // Assert
        assertEquals("Scheduled pickup date cannot be before the due date.", exception.getMessage());
        verify(reservationRepository, never()).save(any());
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationRepository).existsReservationConflict(bookCopyId, scheduledPickupDate, ReservationStatus.PENDING);

    }

    @Test
    void shouldAllowReservationWhenScheduledPickupDateIsAfterDueDate() {
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(5);
        LocalDate dueDate = LocalDate.now().plusDays(3); // Due date is before the scheduled pickup date

        User user = new User();
        user.setId(userId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setBook(book);
        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setStatus(LoanStatus.ACTIVE);
        activeLoan.setBookCopy(bookCopy);
        bookCopy.getLoans().add(activeLoan);

        when(reservationRepository
                .findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                        bookCopyId,
                        scheduledPickupDate,
                        ReservationStatus.PENDING
                )).thenReturn(Optional.empty());

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);

        // Act
        Reservation reservation = service.reservation(
                userId, bookCopyId, scheduledPickupDate
        );

        // Assert
        assertEquals(user, reservation.getUser());
        assertEquals(bookCopy, reservation.getBookCopy());
        assertEquals(scheduledPickupDate, reservation.getScheduledPickupDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(scheduledPickupDate.plusDays(14), reservation.getPlannedReturnDate());

        verify(reservationRepository).save(reservation);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);

    }

    @Test
    void shouldReducePlannedReturnDateWhenNextReservationExists() {
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(5);
        LocalDate dueDate = LocalDate.now().plusDays(3);

        User user = new User();
        user.setId(userId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);

        Reservation nextReservation = new Reservation();
        nextReservation.setScheduledPickupDate(scheduledPickupDate.plusDays(7)); // Next reservation is 7 days in the future
        nextReservation.setBookCopy(bookCopy);
        nextReservation.setStatus(ReservationStatus.PENDING);
        bookCopy.getReservations().add(nextReservation);

        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setStatus(LoanStatus.ACTIVE);
        activeLoan.setBookCopy(bookCopy);
        bookCopy.getLoans().add(activeLoan);

        when(reservationRepository.findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(Optional.of(nextReservation));

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);


        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);

        // Act
        Reservation reservation = service.reservation(
                userId, bookCopyId, scheduledPickupDate
        );

        // Assert

        assertEquals(user, reservation.getUser());
        assertEquals(bookCopy, reservation.getBookCopy());
        assertEquals(scheduledPickupDate, reservation.getScheduledPickupDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(nextReservation.getScheduledPickupDate().minusDays(1), reservation.getPlannedReturnDate());

        verify(reservationRepository).save(reservation);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationRepository).findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
        verify(reservationRepository).existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );

    }


    @Test
    void shouldKeepNormalPlannedReturnDateWhenNextReservationIsFarEnough() {
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(5);
        LocalDate dueDate = LocalDate.now().plusDays(3);

        User user = new User();
        user.setId(userId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);

        Reservation nextReservation = new Reservation();
        nextReservation.setScheduledPickupDate(scheduledPickupDate.plusDays(25)); // Next reservation is 25 days down not change the planned return date
        nextReservation.setBookCopy(bookCopy);
        nextReservation.setStatus(ReservationStatus.PENDING);
        bookCopy.getReservations().add(nextReservation);

        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setStatus(LoanStatus.ACTIVE);
        activeLoan.setBookCopy(bookCopy);
        bookCopy.getLoans().add(activeLoan);

        when(reservationRepository.findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(Optional.of(nextReservation));

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);


        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);

        // Act
        Reservation reservation = service.reservation(
                userId, bookCopyId, scheduledPickupDate
        );

        // Assert

        assertEquals(user, reservation.getUser());
        assertEquals(bookCopy, reservation.getBookCopy());
        assertEquals(scheduledPickupDate, reservation.getScheduledPickupDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(reservation.getScheduledPickupDate().plusDays(14), reservation.getPlannedReturnDate());

        verify(reservationRepository).save(reservation);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationRepository).findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
        verify(reservationRepository).existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );

    }

    @Test
    void shouldThrowExceptionWhenPlannedReturnDateIsNotAfterScheduledPickupDate() {
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(5);
        LocalDate dueDate = LocalDate.now().plusDays(3);

        User user = new User();
        user.setId(userId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);

        Reservation nextReservation = new Reservation();
        nextReservation.setScheduledPickupDate(scheduledPickupDate.plusDays(1)); // Next reservation is 1 day down, which will make
        // the planned return date equal to the scheduled pickup date and  it is not allowed
        nextReservation.setBookCopy(bookCopy);
        nextReservation.setStatus(ReservationStatus.PENDING);
        bookCopy.getReservations().add(nextReservation);

        Loan activeLoan = new Loan();
        activeLoan.setDueDate(dueDate);
        activeLoan.setStatus(LoanStatus.ACTIVE);
        activeLoan.setBookCopy(bookCopy);
        bookCopy.getLoans().add(activeLoan);

        when(reservationRepository.findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(Optional.of(nextReservation));

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);


        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);


        // Assert

        InvalidScheduledPickupDateException exception = assertThrows(InvalidScheduledPickupDateException.class, () -> {
            service.reservation(userId, bookCopyId, scheduledPickupDate);
        });

        assertEquals("Planned return date must be after the scheduled pickup date.", exception.getMessage());

        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);
        verify(reservationRepository).findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
        verify(reservationRepository).existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
        verify(reservationRepository, never()).save(any());


    }

    @Test
    void shouldCreateReservationWhenNoActiveLoanAndNoReservationConflict() {
        Long userId = 1L;
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().plusDays(5);

        User user = new User();
        user.setId(userId);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        bookCopy.setBook(book);

        Loan loan = new Loan();
        loan.setStatus(LoanStatus.RETURNED);
        loan.setBookCopy(bookCopy);
        bookCopy.getLoans().add(loan);

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);
        when(userService.findActiveUserById(userId)).thenReturn(user);


        when(reservationRepository.findFirstByBookCopy_IdAndScheduledPickupDateGreaterThanEqualAndStatusOrderByScheduledPickupDateAsc(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(Optional.empty());

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);

        // Act
        Reservation reservation = service.reservation(userId, bookCopyId, scheduledPickupDate);

        // Assert
        assertEquals(user, reservation.getUser());
        assertEquals(bookCopy, reservation.getBookCopy());
        assertEquals(scheduledPickupDate, reservation.getScheduledPickupDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(scheduledPickupDate.plusDays(14), reservation.getPlannedReturnDate());

        verify(reservationRepository).save(reservation);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(userService).findActiveUserById(userId);

    }
    @Test
    void shouldCancelReservationWhenStatusIsPending() {
        // Arrange
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        Book book = new Book();
        book.setStatus(BookStatus.WITHDRAWING);
        bookCopy.setBook(book);
        reservation.setBookCopy(bookCopy);

        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(reservation));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(reservation.getBookCopy());

        // Act
        Reservation result = service.cancelReservation(reservationId);

        // Assert
        assertSame(reservation, result);
        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertEquals(reservationId, result.getId());

        verify(reservationRepository).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verify(bookService).finalizeWithdrawal(book);

        verifyNoInteractions(userService);

        verifyNoMoreInteractions(
                reservationRepository,
                bookCopyService,
                entityManager,
                bookService
        );

    }

    @Test
    void shouldThrowExceptionWhenReservationStatusIsNotPending() {
        // Arrange
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setStatus(ReservationStatus.COMPLETED);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        reservation.setBookCopy(bookCopy);

        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(reservation));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(reservation.getBookCopy());

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.cancelReservation(reservationId);
        });

        assertEquals("Only pending reservations can be canceled.", exception.getMessage());
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        verify(reservationRepository).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);

        verifyNoInteractions(bookService, userService);

        verifyNoMoreInteractions(
                reservationRepository,
                bookCopyService,
                entityManager
        );
    }
    @Test
    void shouldThrowExceptionWhenCancelingNonexistentReservation() {
        Long id = 1L;
        when(reservationRepository.findById(id)).thenReturn(Optional.empty());

        ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, () -> {
            service.cancelReservation(id);
        });
        assertEquals("Reservation not found.", exception.getMessage());
        verify(reservationRepository).findById(id);
        verifyNoInteractions(bookCopyService);
        verifyNoInteractions(entityManager);
    }

    @Test
    void shouldExpirePendingReservationWhenScheduledPickupDateIsInThePast() {
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        LocalDate today = LocalDate.now();
        LocalDate scheduledPickupDate = today.minusDays(1);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        Book book = new Book();
        book.setStatus(BookStatus.WITHDRAWING);
        bookCopy.setBook(book);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setScheduledPickupDate(scheduledPickupDate);

        when(reservationRepository.findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        )).thenReturn(List.of(reservation));

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        // Act
        service.expireReservations();

        // Assert
        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
        verify(reservationRepository).findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        );
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verify(bookService).finalizeWithdrawal(book);
        verifyNoInteractions(userService);
        verifyNoMoreInteractions(
                reservationRepository,
                bookCopyService,
                entityManager,
                bookService
        );


    }

    @Test
    void shouldNotExpireAnyReservationWhenNoExpiredReservationsExist() {
        LocalDate today = LocalDate.now();

        when(reservationRepository.findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        )).thenReturn(List.of());

        service.expireReservations();
        // Assert
        verify(reservationRepository).findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        );

        verifyNoInteractions(
                bookCopyService,
                entityManager,
                bookService,
                userService
        );

        verifyNoMoreInteractions(reservationRepository);

    }

    @Test
    void shouldNotExpireReservationWhenStatusChangesAfterRefresh() {
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        LocalDate today = LocalDate.now();
        LocalDate scheduledPickupDate = today.minusDays(1);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setScheduledPickupDate(scheduledPickupDate);

        when(reservationRepository.findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        )).thenReturn(List.of(reservation));

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        doAnswer(invocation -> { reservation.setStatus(ReservationStatus.CANCELLED); return null; }).when(entityManager).refresh(reservation);

        service.expireReservations();
        // Assert
        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
        verify(reservationRepository).findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        );
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verifyNoInteractions(bookService, userService);
        verifyNoMoreInteractions(reservationRepository, bookCopyService, entityManager);
    }
    @Test
    void shouldNotExpireReservationWhenPickupDateChangesAfterRefresh() {
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        LocalDate today = LocalDate.now();
        LocalDate scheduledPickupDate = today.minusDays(1);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);

        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setBookCopy(bookCopy);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setScheduledPickupDate(scheduledPickupDate);

        when(reservationRepository.findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        )).thenReturn(List.of(reservation));

        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        doAnswer(invocation -> {
            reservation.setScheduledPickupDate(today.plusDays(1));
            return null;
        }).when(entityManager).refresh(reservation);

        service.expireReservations();
        // Assert
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(today.plusDays(1), reservation.getScheduledPickupDate());
        verify(reservationRepository).findByStatusAndScheduledPickupDateBefore(
                ReservationStatus.PENDING, today
        );
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verifyNoInteractions(bookService, userService);
        verifyNoMoreInteractions(reservationRepository, bookCopyService, entityManager);

    }
    @Test
    void shouldReturnTrueWhenScheduledPickupDateIsNull() {
        // Arrange
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = null;

       boolean result = service.hasReservationConflict(bookCopyId, scheduledPickupDate);
        // Assert
        assertTrue(result);
        verifyNoInteractions(reservationRepository);

    }
    @Test
    void shouldReturnTrueWhenScheduledPickupDateIsInThePast() {
        // Arrange
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now().minusDays(1);

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);

        boolean result = service.hasReservationConflict(bookCopyId, scheduledPickupDate);
        // Assert
        assertTrue(result);
        verify(reservationRepository).existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
    }
    @Test
    void shouldReturnTrueWhenPickupConflictExists() {
        // Arrange
        Long bookCopyId = 1L;
        Long reservationId = 2L;
        LocalDate pickupDate = LocalDate.now();
        LocalDate returnDate = pickupDate.plusDays(14);
        ReservationStatus status = ReservationStatus.PENDING;

        when(reservationRepository.existsPickupConflict(
                bookCopyId,
                reservationId,
                pickupDate,
                returnDate,
                status
        )).thenReturn(true);

        boolean result = service.existsPickupConflict(bookCopyId, reservationId,pickupDate, returnDate, status);

        // Assert
        assertTrue(result);
        verify(reservationRepository).existsPickupConflict(
                bookCopyId,
                reservationId,
                pickupDate,
                returnDate,
                status
        );

    }

    @Test
    void shouldReturnFalseWhenPickupConflictDoesNotExist() {
        // Arrange
        Long bookCopyId = 1L;
        Long reservationId = 2L;
        LocalDate pickupDate = LocalDate.now();
        LocalDate returnDate = pickupDate.plusDays(14);
        ReservationStatus status = ReservationStatus.PENDING;

        when(reservationRepository.existsPickupConflict(
                bookCopyId,
                reservationId,
                pickupDate,
                returnDate,
                status
        )).thenReturn(false);

        boolean result = service.existsPickupConflict(bookCopyId, reservationId,pickupDate, returnDate, status);

        // Assert
        assertFalse(result);
        verify(reservationRepository).existsPickupConflict(
                bookCopyId,
                reservationId,
                pickupDate,
                returnDate,
                status
        );

    }
    @Test
    void shouldReturnFalseWhenScheduledPickupDateIsTodayAndNoConflictExists() {
        // Arrange
        Long bookCopyId = 1L;
        LocalDate scheduledPickupDate = LocalDate.now();

        when(reservationRepository.existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        )).thenReturn(false);

        boolean result = service.hasReservationConflict(bookCopyId, scheduledPickupDate);
        // Assert
        assertFalse(result);
        verify(reservationRepository).existsReservationConflict(
                bookCopyId,
                scheduledPickupDate,
                ReservationStatus.PENDING
        );
    }
    @Test
    void shouldNotCancelReservationWhenStatusChangesAfterRefresh() {

        // Arrange
        Long bookCopyId = 1L;
        Long reservationId = 1L;
        Reservation reservation = new Reservation();
        reservation.setId(reservationId);
        reservation.setStatus(ReservationStatus.PENDING);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        reservation.setBookCopy(bookCopy);

        when(reservationRepository.findById(reservationId)).thenReturn(Optional.of(reservation));
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(reservation.getBookCopy());

        doAnswer(invocation -> {
            reservation.setStatus(ReservationStatus.COMPLETED);
            return null;
        }).when(entityManager).refresh(reservation);

        // Act
        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.cancelReservation(reservationId);
        });

        // Assert

        assertEquals("Only pending reservations can be canceled.", exception.getMessage());
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());

        verify(reservationRepository).findById(reservationId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);
        verify(entityManager).refresh(reservation);
        verifyNoInteractions(bookService, userService);
        verifyNoMoreInteractions(
                reservationRepository,
                bookCopyService,
                entityManager
        );
    }
    @Test
    void shouldThrowExceptionWhenBookIsRemoved() {
        // Arrange
        Long bookCopyId = 1L;
        Long userId = 1L;

        LocalDate today = LocalDate.now().plusDays(1);

        Book book = new Book();
        book.setStatus(BookStatus.REMOVED);

        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(bookCopyId);
        bookCopy.setAvailability(Availability.AVAILABLE);

        bookCopy.setBook(book);
        User user  = new User();
        user.setId(userId);

        when(userService.findActiveUserById(userId)).thenReturn(user);
        when(bookCopyService.findByIdForUpdate(bookCopyId)).thenReturn(bookCopy);

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.reservation(userId, bookCopyId, today);
        });

        assertEquals("Book is not available for reservation.", exception.getMessage());
        assertEquals(BookStatus.REMOVED, book.getStatus());
        assertEquals(Availability.AVAILABLE, bookCopy.getAvailability());

        verify(userService).findActiveUserById(userId);
        verify(bookCopyService).findByIdForUpdate(bookCopyId);

        verifyNoInteractions(
                reservationRepository,
                entityManager,
                bookService
        );

        verifyNoMoreInteractions(userService, bookCopyService);

    }
    @Test
    void shouldThrowExceptionWhenUserIsDeactivated(){
        User user = new User();
        user.setId(1L);
        user.setStatus(UserStatus.DEACTIVATED);

        Book book = new Book();
        book.setStatus(BookStatus.ACTIVE);
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(1L);
        bookCopy.setBook(book);

        LocalDate tomorrow = LocalDate.now().plusDays(1);


        when(bookCopyService.findByIdForUpdate(bookCopy.getId())).thenReturn(bookCopy);

        when(userService.findActiveUserById(user.getId()))
                .thenThrow(new ResourceConflictException("User is not active."));

        ResourceConflictException exception = assertThrows(ResourceConflictException.class, () -> {
            service.reservation(user.getId(), bookCopy.getId(), tomorrow);
        });

        assertEquals("User is not active.", exception.getMessage());
        verify(reservationRepository, never()).save(any(Reservation.class));
        verify(userService).findActiveUserById(user.getId());
        verify(bookCopyService).findByIdForUpdate(bookCopy.getId());


    }
}