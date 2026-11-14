// 编译期占位：本机没有 LWJGL2 jar，但真实客户端里有。
// 只声明云台用到的常量与方法，签名必须与 LWJGL 2.9.x 完全一致。
// 本文件不参与打包。
package org.lwjgl.input;

public class Keyboard {
    public static final int KEY_H = 35;
    public static final int KEY_V = 47;
    public static final int KEY_C = 46;

    public static String getKeyName(int key) {
        return null;
    }
}
