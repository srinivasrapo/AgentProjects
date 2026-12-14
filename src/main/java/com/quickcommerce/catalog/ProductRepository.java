package com.quickcommerce.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, String> {
    List<Product> findByActiveTrueOrderByNameAsc();

    @Query("""
            select p from Product p
            where p.active = true
              and (lower(p.name) like lower(concat('%', :query, '%'))
                or lower(p.category) like lower(concat('%', :query, '%'))
                or lower(p.description) like lower(concat('%', :query, '%')))
            order by p.name
            """)
    List<Product> search(@Param("query") String query);
}
