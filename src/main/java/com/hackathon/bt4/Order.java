package com.hackathon.bt4;

import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;// Entity Order
@Entity
public class Order {
    @Id
    private Long id;
    private Long productId;
    private int quantity;
    private String status; // PENDING, CONFIRMED, FAILED
}

// Scheduled Task
@Scheduled(fixedDelay = 5000) // chạy mỗi 5s
public void processPendingOrders() {
    Session session = HibernateUtils.getSessionFactory().openSession();
    Transaction tx = null;

    try {
        tx = session.beginTransaction();

        List<Order> pendingOrders = session
                .createQuery("FROM Order WHERE status = 'PENDING'", Order.class)
                .list();

        for (Order order : pendingOrders) {
            Product product = session.get(Product.class, order.getProductId());

            if (product != null && product.getStock() >= order.getQuantity()) {
                product.setStock(product.getStock() - order.getQuantity());
                session.update(product);

                order.setStatus("CONFIRMED");
                session.update(order);
            } else {
                order.setStatus("FAILED");
                session.update(order);
            }
        }

        tx.commit();
    } catch (Exception e) {
        if (tx != null) tx.rollback();
        System.out.println("Lỗi xử lý đơn hàng: " + e.getMessage());
    } finally {
        session.close();
    }
}
//Phân tích I/O:
//
//Input: Khách hàng hủy đơn hàng hoặc hệ thống cần hoàn kho.
//
//Output:
//
//Nếu sản phẩm còn tồn tại → kho được hoàn lại, đơn hàng chuyển trạng thái phù hợp.
//
//Nếu sản phẩm đã bị xóa hoặc session timeout → hệ thống rollback, thông báo lỗi thân thiện.
//
//Giải pháp 1 – Transaction + trạng thái Pending:
//
//Khi khách hàng nhấn “Mua ngay”, đơn hàng được tạo với trạng thái PENDING.
//
//Transaction sẽ kiểm tra kho, trừ hàng.
//
//Nếu tất cả thành công → chuyển trạng thái sang CONFIRMED.
//
//Nếu lỗi (sản phẩm bị xóa, session timeout) → rollback, đơn hàng vẫn ở trạng thái PENDING hoặc chuyển sang FAILED.
//
//Ưu điểm: dữ liệu nhất quán, dễ kiểm soát. Nhược điểm: transaction dài có thể gây deadlock nếu không tối ưu.
//
//Giải pháp 2 – Hibernate Interceptor / Scheduled Task:
//
//Khi đơn hàng được tạo, hệ thống chỉ ghi trạng thái PENDING mà chưa trừ kho ngay.
//
//Một Scheduled Task hoặc Interceptor sẽ chạy định kỳ để kiểm tra các đơn hàng PENDING:
//
//Nếu sản phẩm còn tồn tại và kho đủ → trừ kho, chuyển sang CONFIRMED.
//
//Nếu sản phẩm đã bị xóa hoặc hết hàng → chuyển sang FAILED.
//
//Ưu điểm: tránh long-running transaction, giảm deadlock. Nhược điểm: xử lý chậm hơn, cần cơ chế quét định kỳ.