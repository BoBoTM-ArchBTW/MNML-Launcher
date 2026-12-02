package com.mnml.launcher.data.quicksettings;

interface IShizukuShellService {
    void destroy() = 16777114;
    int exec(String command) = 1;
    int toggleHotspot(boolean enable) = 2;
    int isHotspotEnabled() = 3;
}
