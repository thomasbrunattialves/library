package com.thomasalves.library.service;


import com.thomasalves.library.dto.BookCopyInsertDTO;
import com.thomasalves.library.dto.BookCopyUpdateDTO;
import com.thomasalves.library.entities.Book;
import com.thomasalves.library.entities.BookCopy;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.LoanStatus;
import com.thomasalves.library.entities.enums.ReservationStatus;
import com.thomasalves.library.repository.BookCopyRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
import com.thomasalves.library.service.exception.ResourceConflictException;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BookCopyService {

    @Autowired
    private BookCopyRepository bookCopyRepository;

    @Autowired
    private BookService bookService;

    public List<BookCopy> findAll() {
        return bookCopyRepository.findAll();
    }

    public BookCopy findById(Long id) {
        return bookCopyRepository.findById(id).orElseThrow(() -> new ObjectNotFoundException("Book copy not found! Id: " + id));
    }

    public BookCopy insert(BookCopyInsertDTO bookCopyInsertDTO) {

        BookCopy bookCopy = new BookCopy();

        bookCopy.setAvailability(Availability.AVAILABLE);

        bookCopy.setShelfLocation(bookCopyInsertDTO.getShelfLocation());
        Book book = bookService.findBookById(bookCopyInsertDTO.getBookId());
        bookCopy.setBook(book);

        return bookCopyRepository.save(bookCopy);

    }

    @Transactional
    public void delete(Long id) {
        BookCopy bk =  findByIdForUpdate(id);
        boolean hasActiveLoan = bk.getLoans().stream()
                .anyMatch(loan -> loan.getStatus() == LoanStatus.ACTIVE);

        boolean hasPendingReservation = bk.getReservations().stream()
                .anyMatch(reservation ->
                        reservation.getStatus() == ReservationStatus.PENDING);

        if (hasActiveLoan || hasPendingReservation) {
            throw new ResourceConflictException(
                    "Cannot delete book copy with active loans or pending reservations.");
        }
        bookCopyRepository.delete(bk);
    }

    public void update(Long id, BookCopyUpdateDTO bookCopyUpdateDTO) {
        BookCopy bookCopy = findById(id);
        bookCopy.setShelfLocation(bookCopyUpdateDTO.getShelfLocation());
        bookCopyRepository.save(bookCopy);

    }

    public BookCopy findByIdForUpdate(Long id) {
        return bookCopyRepository.findByIdForUpdate(id).orElseThrow(() -> new ObjectNotFoundException("Book copy not found! Id: " + id));
    }


}

