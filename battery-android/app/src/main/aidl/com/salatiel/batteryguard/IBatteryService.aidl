package com.salatiel.batteryguard;
interface IBatteryService {
    String getState(String packageName, int userId) = 0;
    String setProfile(String packageName, int userId, int profile) = 1;
    String restoreState(String packageName, int userId, String savedState) = 2;
    void destroy() = 16777114;
}
