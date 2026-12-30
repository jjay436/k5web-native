package com.k5web.app;

import java.util.regex.Pattern;

/** 机型/协议配置：连上电台读到的版本串命中哪一条，就按哪种协议和名字编码干活。 */
public class Cfg {
    public String name = "未知";
    public String uart = "official";     // official | losehu
    public String charset = "official";  // official | gb2312 | losehu
    public boolean K, H, localmdc, sat, sat2, newpinyin, fm30;

    public int baudRate() {
        return 38400;
    }

    public static class Rule {
        final String regex;
        final String name, uart, charset;
        final boolean K, H, localmdc, sat, sat2, newpinyin, fm30;

        Rule(String regex, String name, String uart, String charset,
             boolean K, boolean H, boolean localmdc, boolean sat, boolean sat2,
             boolean newpinyin, boolean fm30) {
            this.regex = regex;
            this.name = name;
            this.uart = uart;
            this.charset = charset;
            this.K = K;
            this.H = H;
            this.localmdc = localmdc;
            this.sat = sat;
            this.sat2 = sat2;
            this.newpinyin = newpinyin;
            this.fm30 = fm30;
        }
    }

    /** 与站点 navbar 的 configuration_list 一一对应（顺序有讲究：先命中先用）。 */
    private static final Rule[] RULES = new Rule[]{
            new Rule("L_BL[0-9][0-9][0-9]", "LoseHu 引导程序", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU.*P.*K", "LoseHu Patch LTS 扩容版", "losehu", "losehu", true, false, true, false, false, false, true),
            new Rule("LOSEHU.*P.*", "LoseHu Patch LTS", "official", "official", false, false, true, false, false, false, false),
            new Rule("LOSEHU.*D", "LoseHu Doppler", "losehu", "gb2312", false, true, false, true, true, true, false),
            new Rule("UVE.*", "LoseHu 124+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU13[0-9].*HS", "LoseHu 124+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU13[0-9].*H", "LoseHu 124+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU13[0-9].*KS", "LoseHu 120+ 扩容版", "losehu", "gb2312", true, false, false, true, false, false, false),
            new Rule("LOSEHU13[0-9].*K", "LoseHu 120+ 扩容版", "losehu", "gb2312", true, false, false, true, false, false, false),
            new Rule("LOSEHU13[0-9].*", "LoseHu 118+", "official", "official", false, false, false, false, false, false, false),
            new Rule("LOSEHU12[4-9].*HS", "LoseHu 124+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU12[4-9].*H", "LoseHu 124+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, true, false),
            new Rule("LOSEHU12[0-3].*H", "LoseHu 118+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, false, false),
            new Rule("LOSEHU12[0-9].*KS", "LoseHu 120+ 扩容版", "losehu", "gb2312", true, false, false, true, false, false, false),
            new Rule("LOSEHU12[0-9].*K", "LoseHu 120+ 扩容版", "losehu", "gb2312", true, false, false, true, false, false, false),
            new Rule("LOSEHU12[0-9].*", "LoseHu 118+", "official", "official", false, false, false, false, false, false, false),
            new Rule("LOSEHU11[8-9].*H", "LoseHu 118+ 2Mbit 扩容版", "losehu", "gb2312", false, true, false, true, false, false, false),
            new Rule("LOSEHU11[8-9].*K", "LoseHu 118+ 扩容版", "losehu", "gb2312", true, false, false, false, false, false, false),
            new Rule("LOSEHU11[8-9].*", "LoseHu 118+", "official", "official", false, false, false, false, false, false, false),
            new Rule("LOSEHU11[2-7].*K", "LoseHu 117 扩容版", "losehu", "losehu", true, false, false, false, false, false, false),
            new Rule("LOSEHU11[2-7].*", "LoseHu 117", "official", "official", false, false, false, false, false, false, false),
            new Rule("7\\..*", "K1", "official", "gb2312", false, false, false, false, false, false, false),
            new Rule(".*", "Official", "official", "official", false, false, false, false, false, false, false)
    };

    public static Cfg detect(String version) {
        Cfg c = new Cfg();
        String v = version == null ? "" : version.trim();
        for (Rule r : RULES) {
            if (v.isEmpty()) break;
            if (Pattern.compile(r.regex).matcher(v).find()) {
                c.name = r.name;
                c.uart = r.uart;
                c.charset = r.charset;
                c.K = r.K;
                c.H = r.H;
                c.localmdc = r.localmdc;
                c.sat = r.sat;
                c.sat2 = r.sat2;
                c.newpinyin = r.newpinyin;
                c.fm30 = r.fm30;
                return c;
            }
        }
        return c;
    }

    public String describe() {
        StringBuilder sb = new StringBuilder(name);
        sb.append("｜").append("official".equals(uart) ? "标准协议" : "LoseHu 扩展协议");
        sb.append("｜").append("official".equals(charset) ? "英文" : ("gb2312".equals(charset) ? "国标中文" : "LoseHu 中文"));
        return sb.toString();
    }
}
