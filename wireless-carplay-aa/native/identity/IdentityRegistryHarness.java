package hmgapi.mods.wireless;

import hmgapi.mods.wireless.api.CarPlayIdentification;

/** Host fixture proving independent mods can own vehicle and theme contributions. */
public final class IdentityRegistryHarness {
    public static void main(String[] args) {
        IdentityRegistry registry = new IdentityRegistry();
        final StringBuilder log = new StringBuilder();
        registry.logger(new IdentityRegistry.Logger() {
            @Override public void log(String message) { log.append(message).append('\n'); }
        });
        CarPlayIdentification.Connector[] connectors = {
            new CarPlayIdentification.Connector(CarPlayIdentification.VehicleIdentity.CONNECTOR_CCS, 235000),
            new CarPlayIdentification.Connector(CarPlayIdentification.VehicleIdentity.CONNECTOR_AC, 10900)
        };
        registry.registerVehicle("fixture.ev", new CarPlayIdentification.VehicleIdentity("Fixture EV",
                CarPlayIdentification.VehicleIdentity.ENGINE_ELECTRIC, connectors));
        registry.registerTheme("fixture.theme", new CarPlayIdentification.ThemeIdentity("THEME1", 985, "19.0"));
        check("Fixture EV".equals(registry.vehicle().displayName), "vehicle contribution");
        check("THEME1:985:19.0".equals(registry.theme().encoded()), "theme contribution");
        try {
            registry.registerTheme("fixture.conflict", new CarPlayIdentification.ThemeIdentity("OTHER", 1, "19.0"));
            throw new AssertionError("second theme owner accepted");
        } catch (IllegalStateException expected) {}
        registry.removeTheme("fixture.theme");
        check(registry.theme() == null && registry.vehicle() != null, "independent removal");
        check(log.toString().contains("fixture.ev: register vehicle identity"), "vehicle request logged");
        check(log.toString().contains("fixture.theme: register theme identity"), "theme request logged");
        check(log.toString().contains("fixture.conflict: register theme identity"), "rejected request logged");
        check(log.toString().contains("fixture.theme: remove theme identity"), "removal request logged");
        System.out.println("PASS mock mods compose independent vehicle and theme contributions");
        startSession();
    }

    /** The CarPlayStartSession encoder against LIVI's codec vector (iap2-csm tests/vectors.txt). */
    private static void startSession() {
        byte[] livi = StartSession.encode("LIVI", "secret123", 0x24, java.util.Arrays.asList("192.168.2.1"), 3, 49152,
                "dev-1", "aabbcc", "1.0", null, null, 0);
        check(hex(livi).equals("40400060430100350001000900004c49564900000e0001736563726574313233000005000224001000033139322e3136382e322e31"
                + "000005000403000800020000c000000a00036465762d3100000b00046161626263630000080005312e3000"), "LIVI vector");
        CarPlayIdentification.ThemeIdentity theme = new CarPlayIdentification.ThemeIdentity("THEME1", 985, "19.0");
        byte[] themed = StartSession.encode("S", "p", -1, java.util.Arrays.asList("fe80::1", "192.168.0.1"), -1,
                StartSession.AIRPLAY_PORT, "02:00:00:00:00:01", "0001", "950.7.1",
                theme.sdkVersion, theme.assetIdentifier, theme.assetVersion);
        check(hex(themed).equals("404000814301" + "00280001" + "00060000" + "5300" + "00060001" + "7000"
                + "00180003" + hex("fe80::1\u0000192.168.0.1\u0000".getBytes())
                + "00080002" + "00001b58" + "00160003" + hex("02:00:00:00:00:01\0".getBytes())
                + "00090004" + hex("0001\0".getBytes()) + "000c0005" + hex("950.7.1\0".getBytes())
                + "00090006" + hex("19.0\0".getBytes())
                + "00170007" + "000b0000" + hex("THEME1\0".getBytes()) + "00080001" + "000003d9"), "themed 0x4301");
        System.out.println("PASS CarPlayStartSession (0x4301) is encoded byte for byte from the registered theme");
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format("%02x", b & 0xff));
        return s.toString();
    }

    private static void check(boolean value, String what) {
        if (!value) throw new AssertionError(what);
    }
}
