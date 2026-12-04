package com.thomasalves.library.service;

import com.thomasalves.library.dto.BookCopyInsertDTO;
import com.thomasalves.library.entities.Book;
import com.thomasalves.library.entities.BookCopy;
import com.thomasalves.library.entities.enums.Availability;
import com.thomasalves.library.entities.enums.BookStatus;
import com.thomasalves.library.repository.BookCopyRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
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


}
