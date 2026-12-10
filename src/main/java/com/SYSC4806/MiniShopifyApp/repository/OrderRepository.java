package com.SYSC4806.MiniShopifyApp.repository;

import java.util.ArrayList;
import java.util.List;
import com.SYSC4806.MiniShopifyApp.model.User;
import org.hibernate.usertype.DynamicParameterizedType.ParameterType;
import org.springframework.data.jpa.repository.JpaRepository;
import com.SYSC4806.MiniShopifyApp.model.Order;
import com.SYSC4806.MiniShopifyApp.model.Product;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUser(User user);
}
