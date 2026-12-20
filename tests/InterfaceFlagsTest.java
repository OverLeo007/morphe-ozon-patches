package local.ozon;

public final class InterfaceFlagsTest {
    public static void main(String[] args) {
        if (InterfaceFlags.find("unknown", "mobile_catalog") != null) throw new AssertionError();
        if (InterfaceFlags.ALL.size() != 16) throw new AssertionError("Unexpected toggle count");
        for (InterfaceFlags flag : InterfaceFlags.ALL.values()) {
            if (flag.title.isEmpty() || flag.description.length() < 25 ||
                    InterfaceFlags.find(flag.key, flag.service) != flag ||
                    InterfaceFlags.find(flag.key, "other") != null) throw new AssertionError(flag.key);
            for (boolean original : new boolean[]{true, false}) {
                if (flag.resolve(original) != original) throw new AssertionError(flag.key);
                flag.override = !original;
                if (flag.resolve(original) == original || flag.observed != original) throw new AssertionError(flag.key);
                flag.override = null;
                if (flag.resolve(!original) == original) throw new AssertionError("Did not follow updated default");
            }
        }
    }
}
