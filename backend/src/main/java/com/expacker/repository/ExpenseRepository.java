package com.expacker.repository;

import com.expacker.entity.Expense;
import com.expacker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    // Find expenses belonging to a specific user ordered by expense date descending
    List<Expense> findAllByUserOrderByExpenseDateDesc(User user);

    // Find single expense by ID and user for secure authorization check
    Optional<Expense> findByIdAndUser(Long id, User user);

    // Find user expenses by category (case-insensitive)
    List<Expense> findByUserAndCategoryIgnoreCaseOrderByExpenseDateDesc(User user, String category);

    // Find user expenses within a date range
    List<Expense> findByUserAndExpenseDateBetweenOrderByExpenseDateDesc(User user, LocalDate startDate, LocalDate endDate);

    // Sum amount of user expenses for a specific month and year
    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user = :user AND YEAR(e.expenseDate) = :year AND MONTH(e.expenseDate) = :month")
    BigDecimal sumAmountByUserAndYearAndMonth(@Param("user") User user, @Param("year") int year, @Param("month") int month);
}
