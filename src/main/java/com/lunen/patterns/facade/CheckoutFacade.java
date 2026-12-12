package com.lunen.patterns.facade;

import com.lunen.dao.CartDAO;
import com.lunen.dao.OrderDAO;
import com.lunen.model.CartItem;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.Payment;
import com.lunen.model.User;
import com.lunen.model.UserAddress;
import com.lunen.patterns.builder.CustomPCBuilder;
import com.lunen.patterns.factory.PaymentFactory;
import com.lunen.patterns.observer.OrderSubject;
import com.lunen.patterns.state.OrderState;
import com.lunen.patterns.state.OrderStateHelper;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Facade Tasarım Deseni:
 * Ödeme doğrulama (PaymentFactory), sepet ve toplama PC bütünlük kontrolü (CartDAO / CustomPCBuilder),
 * sipariş kaydı (OrderDAO), durum geçişi kuralları (OrderState) ve stok/geçmiş/bildirim yan etkilerini
 * (OrderSubject -> StockObserver, AuditLogObserver, NotificationObserver) tek bir temiz arayüzde orkestre eder.
 */
public class CheckoutFacade {

    private final CartDAO cartDAO;
    private final OrderDAO orderDAO;
    private final OrderSubject orderSubject;

    public CheckoutFacade() {
        this(new CartDAO(), new OrderDAO(), OrderSubject.createDefault());
    }

    public CheckoutFacade(CartDAO cartDAO, OrderDAO orderDAO) {
        this(cartDAO, orderDAO, OrderSubject.createDefault());
    }

    public CheckoutFacade(CartDAO cartDAO, OrderDAO orderDAO, OrderSubject orderSubject) {
        this.cartDAO = cartDAO != null ? cartDAO : new CartDAO();
        this.orderDAO = orderDAO != null ? orderDAO : new OrderDAO();
        this.orderSubject = orderSubject != null ? orderSubject : OrderSubject.createDefault();
    }

    /**
     * Kredi/Banka kartı ile ödeme ve sipariş oluşturma sürecini tek adımda tamamlar.
     */
    public Order completeCreditCardCheckout(UserAddress address,
                                            String orderNote,
                                            String cardHolder,
                                            String cardNumber,
                                            String expiryDate,
                                            String cvv) {
        return completeCheckout(address, orderNote, "KART", cardHolder, cardNumber, expiryDate, cvv);
    }

    /**
     * Havale / EFT (IBAN) ile ödeme ve sipariş oluşturma sürecini tek adımda tamamlar.
     */
    public Order completeIbanCheckout(UserAddress address,
                                      String orderNote,
                                      String senderFullName,
                                      String senderIban) {
        return completeCheckout(address, orderNote, "IBAN", senderFullName, senderIban);
    }

    /**
     * Aktif müşterinin sepetindeki kalemleri doğrular, PaymentFactory üzerinden ödemeyi gerçekleştirir,
     * siparişi kaydeder, Observer'ları tetikler (stok düşümü, kritik stok uyarısı, durum geçmişi, bildirim)
     * ve sepeti temizleyerek oluşturulan Order nesnesini döndürür.
     */
    public Order completeCheckout(UserAddress address,
                                  String orderNote,
                                  String paymentMethod,
                                  String... paymentParams) {
        Payment payment = PaymentFactory.createPayment(paymentMethod, paymentParams);
        return executeCheckout(address, orderNote, payment, true);
    }

    /**
     * Dışarıdan oluşturulmuş bir Payment nesnesi ile sipariş tamamlama akışını çalıştırır.
     */
    public Order completeCheckout(UserAddress address, String orderNote, Payment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Ödeme bilgisi boş olamaz.");
        }
        boolean needsPayCall = payment.getPaymentReference() == null || payment.getPaymentReference().isBlank();
        return executeCheckout(address, orderNote, payment, needsPayCall);
    }

    private Order executeCheckout(UserAddress address,
                                  String orderNote,
                                  Payment payment,
                                  boolean invokePay) {
        // 1. Aktif müşteri oturumu doğrulaması
        SessionManager session = SessionManager.getInstance();
        session.requireCustomer();
        User customer = session.getCurrentUser();

        // 2. Teslimat adresi doğrulaması
        if (address == null) {
            throw new IllegalArgumentException("Sipariş oluşturmak için bir teslimat adresi seçilmelidir.");
        }
        if (address.getUserId() > 0 && address.getUserId() != customer.getId()) {
            throw new SecurityException("Başka bir kullanıcıya ait teslimat adresi kullanılamaz.");
        }
        String formattedAddress = formatShippingAddress(address);
        if (formattedAddress.isBlank()) {
            throw new IllegalArgumentException("Teslimat adresi bilgisi eksik.");
        }

        // 3. Sepet boşluk ve toplama PC bütünlük kontrolü
        List<CartItem> cartItems = cartDAO.getCartItems(customer.getId());
        if (cartItems == null || cartItems.isEmpty()) {
            throw new IllegalStateException("Sepetiniz boş olduğu için sipariş oluşturulamaz.");
        }
        validateCustomPcBundles(cartItems);

        // 4. Sepet kalemlerinden sipariş kalemlerini ve güncel tutarları oluştur
        double subtotal = 0.0;
        List<OrderItem> orderItems = new ArrayList<>(cartItems.size());
        for (CartItem ci : cartItems) {
            subtotal += ci.getLineTotal();

            OrderItem oi = new OrderItem();
            oi.setVariantId(ci.getVariantId());
            oi.setProductName(ci.getProductName());
            oi.setVariantName(ci.getVariantName());
            oi.setQuantity(ci.getQuantity());
            oi.setUnitPrice(ci.getUnitPrice());
            oi.setBundleName(ci.getBundleName());
            orderItems.add(oi);
        }

        double shippingFee = Order.calculateShippingFee(subtotal);
        double totalAmount = subtotal + shippingFee;

        // 5. Ödeme doğrulaması ve referans üretimi
        if (invokePay) {
            boolean approved = payment.pay(totalAmount);
            if (!approved) {
                throw new IllegalStateException("Ödeme işlemi onaylanamadı.");
            }
        }

        // 6. Sipariş ve kalemlerin veritabanına kaydedilmesi (OrderDAO stok yeterliliğini transaction içinde doğrular)
        Order order = new Order();
        order.setUserId(customer.getId());
        order.setCustomerName(customer.getFullName());
        order.setCustomerEmail(customer.getEmail());
        order.setSubtotalAmount(subtotal);
        order.setShippingFee(shippingFee);
        order.setTotalAmount(totalAmount);
        order.setShippingAddressTitle(address.getTitle());
        order.setShippingAddress(formattedAddress);
        order.setOrderNote(orderNote);
        order.setPaymentMethod(payment.getMethodName());
        order.setPaymentRef(payment.getPaymentReference());
        order.setStatus(OrderStatus.CREATED);

        orderDAO.createOrder(order, orderItems);

        // 7. Observer bildirimi:
        //    - StockObserver: varyant stoklarını düşer ve <10 kalanlar için STOCK_ALERT üretir
        //    - AuditLogObserver: order_status_history tablosuna ilk CREATED kaydını yazar
        //    - NotificationObserver: müşteriye sipariş oluşturuldu bildirimi yazar
        orderSubject.notifyObservers(
                order,
                order.getItems(),
                null,
                OrderStatus.CREATED,
                customer.getId(),
                OrderSubject.EVENT_ORDER_CREATED
        );

        // 8. Sepetin temizlenmesi ve güncel sipariş nesnesinin döndürülmesi
        cartDAO.clearCart(customer.getId());

        Order persisted = orderDAO.getOrderById(order.getId());
        return persisted != null ? persisted : order;
    }

    /**
     * Müşteri veya yetkili personel tarafından sipariş iptalini OrderState + OrderSubject üzerinden yürütür.
     * Müşteriler yalnızca CREATED ve APPROVED aşamasındaki kendi siparişlerini iptal edebilir;
     * MANAGE_ORDERS yetkili personel PREPARING aşamasındaki siparişleri de iptal edebilir.
     */
    public Order cancelOrder(Order order) {
        if (order == null || order.getId() <= 0) {
            throw new IllegalArgumentException("İptal edilecek geçerli bir sipariş belirtilmelidir.");
        }
        Order updated = cancelOrder(order.getId());
        order.setStatus(updated.getStatus());
        return updated;
    }

    /**
     * Sipariş kimliği üzerinden State ve Observer desenleriyle güvenli sipariş iptali gerçekleştirir.
     */
    public Order cancelOrder(int orderId) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (orderId <= 0) {
            throw new IllegalArgumentException("İptal edilecek geçerli bir sipariş belirtilmelidir.");
        }

        boolean canManageOrders = session.hasPermission(Permission.MANAGE_ORDERS);
        if (!canManageOrders) {
            session.requireCustomer();
        }

        // getOrderById müşteri için sahiplik kontrolünü de doğrular ve kalemleri yükler
        Order freshOrder = orderDAO.getOrderById(orderId);
        if (freshOrder == null) {
            throw new IllegalArgumentException("İptal edilecek sipariş bulunamadı.");
        }

        OrderStatus oldStatus = freshOrder.getStatus();
        OrderState currentState = OrderStateHelper.fromOrder(freshOrder);
        currentState.cancel(freshOrder, canManageOrders);
        OrderStatus newStatus = freshOrder.getStatus();

        orderDAO.updateOrderStatus(freshOrder.getId(), newStatus);

        int actorUserId = session.getCurrentUser().getId();
        orderSubject.notifyObservers(
                freshOrder,
                freshOrder.getItems(),
                oldStatus,
                newStatus,
                actorUserId,
                OrderSubject.EVENT_ORDER_CANCELLED
        );

        return freshOrder;
    }

    /**
     * Yetkili personel (MANAGE_ORDERS) için siparişi State kurallarına göre bir sonraki aşamaya ilerletir
     * ve Observer'ları (durum geçmişi + müşteri bildirimi) tetikler.
     */
    public Order advanceOrderStatus(Order order) {
        if (order == null || order.getId() <= 0) {
            throw new IllegalArgumentException("Durumu ilerletilecek geçerli bir sipariş belirtilmelidir.");
        }
        Order updated = advanceOrderStatus(order.getId());
        order.setStatus(updated.getStatus());
        return updated;
    }

    /**
     * Sipariş kimliği üzerinden State kurallarına göre bir sonraki duruma geçiş yapar.
     */
    public Order advanceOrderStatus(int orderId) {
        SessionManager session = SessionManager.getInstance();
        session.requirePermission(Permission.MANAGE_ORDERS);

        if (orderId <= 0) {
            throw new IllegalArgumentException("Durumu ilerletilecek geçerli bir sipariş belirtilmelidir.");
        }

        Order freshOrder = orderDAO.getOrderById(orderId);
        if (freshOrder == null) {
            throw new IllegalArgumentException("Güncellenecek sipariş bulunamadı.");
        }

        OrderStatus oldStatus = freshOrder.getStatus();
        OrderState currentState = OrderStateHelper.fromOrder(freshOrder);
        currentState.next(freshOrder);
        OrderStatus newStatus = freshOrder.getStatus();

        orderDAO.updateOrderStatus(freshOrder.getId(), newStatus);

        int actorUserId = session.getCurrentUser().getId();
        orderSubject.notifyObservers(
                freshOrder,
                freshOrder.getItems(),
                oldStatus,
                newStatus,
                actorUserId,
                OrderSubject.EVENT_STATUS_CHANGED
        );

        return freshOrder;
    }

    /**
     * Aktif oturumun yetkisine göre siparişin geçebileceği sonraki durumları OrderState üzerinden döndürür.
     */
    public List<OrderStatus> getAllowedNextStatuses(Order order) {
        OrderState state = OrderStateHelper.fromOrder(order);
        boolean canManageOrders = SessionManager.getInstance().hasPermission(Permission.MANAGE_ORDERS);
        return state.getAllowedNextStatuses(canManageOrders);
    }

    public OrderSubject getOrderSubject() {
        return orderSubject;
    }

    private void validateCustomPcBundles(List<CartItem> cartItems) {
        Map<String, List<CartItem>> bundles = new LinkedHashMap<>();
        for (CartItem item : cartItems) {
            if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
                bundles.computeIfAbsent(item.getBundleName().trim(), k -> new ArrayList<>()).add(item);
            }
        }

        for (Map.Entry<String, List<CartItem>> entry : bundles.entrySet()) {
            Set<String> presentTypes = new HashSet<>();
            for (CartItem part : entry.getValue()) {
                if (part.getPcPartType() != null && !part.getPcPartType().isBlank()) {
                    presentTypes.add(part.getPcPartType().trim().toUpperCase(Locale.ROOT));
                }
            }
            if (!presentTypes.containsAll(CustomPCBuilder.REQUIRED_PARTS)) {
                throw new IllegalStateException(
                        "\"" + entry.getKey() + "\" toplama PC paketinde eksik bileşenler bulunuyor ("
                                + presentTypes.size() + "/" + CustomPCBuilder.REQUIRED_PARTS.size()
                                + "). Lütfen tüm zorunlu parçaları tamamlayın."
                );
            }
        }
    }

    private String formatShippingAddress(UserAddress address) {
        String recipient = address.getRecipientFullName() != null ? address.getRecipientFullName().trim() : "";
        String phone = address.getPhone() != null ? address.getPhone().trim() : "";
        String detail = address.getFormattedAddress() != null ? address.getFormattedAddress().trim() : "";

        if (detail.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (!recipient.isEmpty()) {
            sb.append(recipient);
            if (!phone.isEmpty()) {
                sb.append(" (").append(phone).append(")");
            }
            sb.append(" — ");
        } else if (!phone.isEmpty()) {
            sb.append("(").append(phone).append(") — ");
        }
        sb.append(detail);
        return sb.toString();
    }
}
