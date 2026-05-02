package cn.gcte.weiqibox.weiqi.struct;

public record Position(int x, int y) {
    // record 会自动生成正确的 equals 和 hashCode
    // 可以直接使用 new Position(x, y)，无需 of() 方法


}