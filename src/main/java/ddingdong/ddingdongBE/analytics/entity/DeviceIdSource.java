package ddingdong.ddingdongBE.analytics.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DeviceIdSource {
    CLIENT("client"),
    SERVER("server");

    private final String value;
}
