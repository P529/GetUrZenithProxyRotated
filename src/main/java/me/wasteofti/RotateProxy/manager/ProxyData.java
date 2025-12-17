package me.wasteofti.RotateProxy.manager;

public class ProxyData {
    public String address;
    public long latency = -1;
    public boolean used = false;
    public long lastChecked = 0;

    public ProxyData() {
    }

    public ProxyData(String address) {
        this.address = address;
    }
}
