package ddingdong.ddingdongBE.analytics.service.dto;

import ddingdong.ddingdongBE.analytics.entity.DeviceIdSource;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public record DeviceIdentity(String deviceId, DeviceIdSource source) {

    private static final Pattern VALID_DEVICE_ID = Pattern.compile(
            "[0-9a-fA-F]{32}|[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");
    private static final Pattern ALL_ZERO_DEVICE_ID = Pattern.compile("[0-]+");

    public static DeviceIdentity from(List<String> deviceIdHeaders) {
        if (deviceIdHeaders != null && deviceIdHeaders.size() == 1 && isValid(deviceIdHeaders.get(0))) {
            return new DeviceIdentity(deviceIdHeaders.get(0), DeviceIdSource.CLIENT);
        }
        return new DeviceIdentity(UUID.randomUUID().toString(), DeviceIdSource.SERVER);
    }

    private static boolean isValid(String deviceId) {
        return deviceId != null
                && VALID_DEVICE_ID.matcher(deviceId).matches()
                && !ALL_ZERO_DEVICE_ID.matcher(deviceId).matches();
    }
}
