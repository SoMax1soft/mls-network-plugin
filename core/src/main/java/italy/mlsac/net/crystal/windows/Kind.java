// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

public enum Kind {
    CRYSTAL("crystal"), ANCHOR("anchor"), TOTEM("totem"), SURROUND("surround"), WEB("web");

    private final String code;

    Kind(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
