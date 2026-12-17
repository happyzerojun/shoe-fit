package com.shoefit.payment;

import com.shoefit.common.BusinessException;
import com.shoefit.common.NotFoundException;
import com.shoefit.measurement.FootMeasurementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 결제 흐름: ready(주문 만들기) → 브라우저에서 PG 결제창 → confirm(승인).
 *
 * confirm 은 트랜잭션 3구간으로 나눈다.
 *  1) 짧은 조회 트랜잭션: 주문·금액 검증
 *  2) 트랜잭션 밖: PG 승인 API 호출(최대 10초). 이 동안 DB 커넥션을 잡지 않아 풀 고갈을 막는다.
 *  3) 짧은 쓰기 트랜잭션: DONE 으로 변경. @Version 으로 동시 승인 중 하나만 성공.
 * 2) 성공 후 3)이 실패하면 "PG 는 승인, DB 는 READY" 가 된다 → ERROR 로그(orderId)로 남기고 대사(수동 확인) 대상.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    public static final int PRICE = 2_900;
    static final String ORDER_NAME = "운동화 사이즈 상세 진단";

    private final PaymentRepository paymentRepository;
    private final FootMeasurementRepository measurementRepository;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final Clock clock;

    public ReadyResponse ready(Long memberId, Long measurementId) {
        Payment payment = tx.execute(s -> {
            measurementRepository.findByIdAndMemberId(measurementId, memberId)
                    .orElseThrow(() -> new NotFoundException("측정 기록을 찾을 수 없어요."));
            return paymentRepository.findByMeasurementId(measurementId).orElse(null);
        });
        if (payment == null) payment = createOrFetch(memberId, measurementId);
        if (payment.getStatus() == PaymentStatus.DONE) {
            throw new BusinessException("ALREADY_PAID", "이미 결제한 진단이에요.");
        }
        return new ReadyResponse(payment.getOrderId(), payment.getAmount(), ORDER_NAME, gateway.mode());
    }

    // 동시에 두 번 눌러도 UNIQUE(measurement_id) 덕에 한 건만 생긴다. 진 쪽은 다시 읽는다.
    private Payment createOrFetch(Long memberId, Long measurementId) {
        try {
            return tx.execute(s -> paymentRepository.saveAndFlush(new Payment(memberId, measurementId,
                    "shoefit-" + UUID.randomUUID(), PRICE, LocalDateTime.now(clock))));
        } catch (DataIntegrityViolationException dup) {
            return paymentRepository.findByMeasurementId(measurementId).orElseThrow(() -> dup);
        }
    }

    public ConfirmResponse confirm(Long memberId, String paymentKey, String orderId, int amount) {
        Payment payment = paymentRepository.findByOrderIdAndMemberId(orderId, memberId)
                .orElseThrow(() -> new NotFoundException("주문을 찾을 수 없어요."));
        if (payment.getStatus() == PaymentStatus.DONE) {
            return new ConfirmResponse(payment.getMeasurementId(), true);     // 새로고침 등 중복 요청은 성공으로
        }
        if (payment.getAmount() != amount) {
            // 브라우저가 보낸 금액을 믿지 않는다(위변조 방지).
            throw new BusinessException("AMOUNT_MISMATCH", "결제 금액이 맞지 않아요.");
        }

        gateway.confirm(paymentKey, orderId, payment.getAmount());   // 트랜잭션 밖. PG 에는 서버에 저장한 금액을 보낸다

        try {
            tx.executeWithoutResult(s -> {
                Payment p = paymentRepository.findById(payment.getId()).orElseThrow();
                if (p.getStatus() != PaymentStatus.DONE) p.approve(paymentKey, LocalDateTime.now(clock));
            });
        } catch (ObjectOptimisticLockingFailureException race) {
            // 다른 요청이 먼저 DONE 처리했다. 결과는 같다.
            log.info("payment already approved concurrently orderId={}", orderId);
        } catch (RuntimeException e) {
            log.error("PG approved but DB update failed. RECONCILE orderId={} paymentKey={}", orderId, paymentKey, e);
            throw e;
        }
        return new ConfirmResponse(payment.getMeasurementId(), true);
    }

    public record ReadyResponse(String orderId, int amount, String orderName, String mode) {}

    public record ConfirmResponse(Long measurementId, boolean paid) {}
}
