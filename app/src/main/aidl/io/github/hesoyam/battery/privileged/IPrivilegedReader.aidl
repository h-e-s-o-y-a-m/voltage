package io.github.hesoyam.battery.privileged;

// Runs in a Shizuku user-service process with shell privileges. Read-only by design.
interface IPrivilegedReader {
    // Shizuku calls this transaction code to stop the service.
    void destroy() = 16777114;

    // Returns "path=value" lines for whitelisted files under /sys/class/power_supply.
    String readPowerSupply() = 1;
}
