package com.empasy.sync.kkumz.common;

import lombok.Getter;

/**
 * 원격 SyncShop 등 외부 서비스가 4xx 비즈니스 오류(재고 부족, 권한 없음, 잘못된 파라미터 등)를
 * 반환했을 때 서킷 브레이커를 열지 않고 정확한 HTTP 상태 코드로 전파하기 위한 예외.
 */
@Getter
public class RemoteBusinessException extends RuntimeException {

    private final int httpStatus;

    public RemoteBusinessException(int httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus >= 400 && httpStatus < 500 ? httpStatus : 400;
    }
}
