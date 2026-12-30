package com.k5web.app;

import java.util.ArrayList;
import java.util.List;

/**
 * 卫星轨道计算（Kepler + J2 长期摄动）。
 * 精度不如 SGP4，但过境时刻误差通常在 1~2 分钟内，够写频用。
 */
public final class Sat {
    public static final double MU = 398600.4418;      // km^3/s^2
    public static final double RE = 6378.137;          // km
    public static final double J2 = 1.08262998905e-3;

    public String name = "";
    public int norad;
    public double a, e, inc, raan, argp, m0, epochJd;
    public double raanDot, argpDot, mDot;              // rad/s

    public static class Pos {
        public double az, el, range, rangeRate;
        public double latSat, lonSat, altSat;
    }

    public static class Pass {
        public long aos, los;       // 毫秒
        public double maxEl;
        public long tMaxEl;
        public String toString() {
            return Tools.stamp(aos) + " → " + Tools.stamp(los) + "　最高 " + Math.round(maxEl) + "°";
        }
    }

    /** TLE 第二行解析。line1 用来取历元。 */
    public static Sat fromTle(String name, String l1, String l2) {
        Sat s = new Sat();
        s.name = name == null ? "" : name.trim();
        try {
            s.norad = Integer.parseInt(l2.substring(2, 7).trim());
            double incDeg = Double.parseDouble(l2.substring(8, 16).trim());
            double raanDeg = Double.parseDouble(l2.substring(17, 25).trim());
            double ecc = Double.parseDouble("0." + l2.substring(26, 33).trim());
            double argpDeg = Double.parseDouble(l2.substring(34, 42).trim());
            double maDeg = Double.parseDouble(l2.substring(43, 51).trim());
            double n = Double.parseDouble(l2.substring(52, 63).trim());   // rev/day

            double yr = Double.parseDouble(l1.substring(18, 20).trim());
            double day = Double.parseDouble(l1.substring(20, 32).trim());
            int year = yr < 57 ? 2000 + (int) yr : 1900 + (int) yr;
            s.epochJd = jdOf(year, day);

            s.e = ecc;
            s.inc = Math.toRadians(incDeg);
            double nRad = n * 2 * Math.PI / 86400.0;                        // rad/s
            s.a = Math.pow(MU / (nRad * nRad), 1.0 / 3.0);
            s.m0 = Math.toRadians(maDeg);

            // J2 长期项
            double p = s.a * (1 - s.e * s.e);
            double nJ2 = 1.5 * J2 * (RE / p) * (RE / p) * nRad;
            double cosi = Math.cos(s.inc);
            s.raanDot = -nJ2 * cosi;
            s.argpDot = nJ2 * (2 - 2.5 * Math.sin(s.inc) * Math.sin(s.inc));
            s.mDot = nRad + nJ2 * Math.sqrt(1 - s.e * s.e) * (1 - 1.5 * Math.sin(s.inc) * Math.sin(s.inc));
            s.raan = Math.toRadians(raanDeg);
            s.argp = Math.toRadians(argpDeg);
            // 把数值都换算成历元时刻的基准
            return s;
        } catch (Exception ex) {
            return null;
        }
    }

    private static double jdOf(int year, double dayOfYear) {
        return jd(year, 1, 1, 0, 0, 0) + dayOfYear - 1.0;
    }

    public static double jd(int y, int mo, int d, int h, int mi, int s) {
        int a = (14 - mo) / 12, yy = y + 4800 - a, mm = mo + 12 * a - 3;
        int jdn = d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
        return jdn + (h - 12) / 24.0 + mi / 1440.0 + s / 86400.0;
    }

    public static double gmst(double jdUtc) {
        double t = (jdUtc - 2451545.0) / 36525.0;
        double g = 280.46061837 + 360.98564736629 * (jdUtc - 2451545.0)
                + 0.000387933 * t * t - t * t * t / 38710000.0;
        g = g % 360.0;
        if (g < 0) g += 360.0;
        return Math.toRadians(g);
    }

    /** 给定时刻的卫星 ECI 位置/速度（km, km/s）。 */
    private double[] eci(double jdUtc) {
        double dt = (jdUtc - epochJd) * 86400.0;      // 秒
        double m = m0 + mDot * dt;
        m = m % (2 * Math.PI);
        if (m < 0) m += 2 * Math.PI;
        double raan = this.raan + raanDot * dt;
        double argp = this.argp + argpDot * dt;

        double ea = m;
        for (int i = 0; i < 30; i++) {
            double f = ea - e * Math.sin(ea) - m;
            double fp = 1 - e * Math.cos(ea);
            double d = f / fp;
            ea -= d;
            if (Math.abs(d) < 1e-12) break;
        }
        double cosE = Math.cos(ea), sinE = Math.sin(ea);
        double xp = a * (cosE - e);
        double yp = a * Math.sqrt(1 - e * e) * sinE;
        double sq = Math.sqrt(MU / a);
        double vxp = -sq * sinE / (1 - e * cosE);
        double vyp = sq * Math.sqrt(1 - e * e) * cosE / (1 - e * cosE);

        double cO = Math.cos(raan), sO = Math.sin(raan);
        double cw = Math.cos(argp), sw = Math.sin(argp);
        double ci = Math.cos(inc), si = Math.sin(inc);

        double x = xp * (cO * cw - sO * sw * ci) - yp * (cO * sw + sO * cw * ci);
        double y = xp * (sO * cw + cO * sw * ci) - yp * (sO * sw - cO * cw * ci);
        double z = xp * (sw * si) + yp * (cw * si);
        double vx = vxp * (cO * cw - sO * sw * ci) - vyp * (cO * sw + sO * cw * ci);
        double vy = vxp * (sO * cw + cO * sw * ci) - vyp * (sO * sw - cO * cw * ci);
        double vz = vxp * (sw * si) + vyp * (cw * si);
        return new double[]{x, y, z, vx, vy, vz};
    }

    /** 观测站（经纬度、海拔）在 ECI 里的位置。 */
    private static double[] observerEci(double latDeg, double lonDeg, double altKm, double gmst) {
        double lat = Math.toRadians(latDeg), lon = Math.toRadians(lonDeg);
        double f = 1 / 298.257223563;
        double c = 1 / Math.sqrt(Math.cos(lat) * Math.cos(lat) + (1 - f) * (1 - f) * Math.sin(lat) * Math.sin(lat));
        double s = (1 - f) * (1 - f) * c;
        double rho = (RE * c + altKm) * Math.cos(lat);
        double zz = (RE * s + altKm) * Math.sin(lat);
        double x = rho * Math.cos(lon + gmst);
        double y = rho * Math.sin(lon + gmst);
        return new double[]{x, y, zz, 0, 0, 0};
    }

    public Pos observe(long timeMs, double latDeg, double lonDeg, double altKm) {
        double jdUtc = 2440587.5 + timeMs / 86400000.0;
        // JD 是 UT1，这里按 UTC 处理，误差 <1 秒
        double g = gmst(jdUtc);
        double[] p = eci(jdUtc);
        double[] o = observerEci(latDeg, lonDeg, altKm, g);

        double dx = p[0] - o[0], dy = p[1] - o[1], dz = p[2] - o[2];
        double range = Math.sqrt(dx * dx + dy * dy + dz * dz);

        // site 的地理经纬度方向
        double lat = Math.toRadians(latDeg);
        double sl = Math.sin(lat), cl = Math.cos(lat);
        double sg = Math.sin(g), cg = Math.cos(g);

        double up = cl * cg * dx + cl * sg * dy + sl * dz;
        double east = -sg * dx + cg * dy;
        double north = -sl * cg * dx - sl * sg * dy + cl * dz;

        Pos r = new Pos();
        r.range = range;
        r.el = Math.toDegrees(Math.asin(up / range));
        double az = Math.toDegrees(Math.atan2(east, north));
        if (az < 0) az += 360;
        r.az = az;

        double vr = (dx * (p[3] - o[3]) + dy * (p[4] - o[4]) + dz * (p[5] - o[5])) / range;
        r.rangeRate = vr;
        return r;
    }

    /** 找出未来 hours 小时内、仰角高于 minEl 的过境。 */
    public List<Pass> passes(long fromMs, int hours, double lat, double lon, double altKm, double minEl) {
        List<Pass> out = new ArrayList<Pass>();
        long step = 30000;
        long end = fromMs + hours * 3600000L;
        double prevEl = observe(fromMs, lat, lon, altKm).el;
        long aos = 0, los = 0;
        double bestEl = -90;
        long bestT = 0;
        boolean inPass = prevEl > 0;
        if (inPass) {
            aos = fromMs;
            bestEl = prevEl;
            bestT = fromMs;
        }
        for (long t = fromMs + step; t <= end; t += step) {
            double el = observe(t, lat, lon, altKm).el;
            if (prevEl <= 0 && el > 0) {
                aos = refine(t - step, t, lat, lon, altKm, true);
                bestEl = el;
                bestT = t;
                inPass = true;
            } else if (inPass) {
                if (el > bestEl) {
                    bestEl = el;
                    bestT = t;
                }
                if (prevEl > 0 && el <= 0) {
                    los = refine(t - step, t, lat, lon, altKm, false);
                    if (bestEl >= minEl) {
                        Pass p = new Pass();
                        p.aos = aos;
                        p.los = los;
                        p.maxEl = bestEl;
                        p.tMaxEl = bestT;
                        out.add(p);
                    }
                    inPass = false;
                }
            }
            prevEl = el;
        }
        return out;
    }

    /** 二分找到仰角过 0 的时刻。 */
    private long refine(long lo, long hi, double lat, double lon, double altKm, boolean rising) {
        for (int i = 0; i < 40; i++) {
            long mid = (lo + hi) / 2;
            double el = observe(mid, lat, lon, altKm).el;
            if ((el > 0) == rising) hi = mid;
            else lo = mid;
            if (hi - lo < 500) break;
        }
        return (lo + hi) / 2;
    }

    /** 多普勒频移表：每秒一条 [上行偏移Hz, 下行偏移Hz]。 */
    public List<double[]> doppler(long startMs, long endMs, double lat, double lon, double altKm) {
        List<double[]> out = new ArrayList<double[]>();
        for (long t = startMs; t <= endMs; t += 1000) {
            Pos p = observe(t, lat, lon, altKm);
            double k = p.rangeRate / 299792.458;      // 相对速度 / 光速
            out.add(new double[]{-k, -k});            // 接近时为负的距离变化率 → 正向偏移
        }
        return out;
    }
}
