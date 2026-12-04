package com.vexelskies.mod;
import java.io.*; import java.util.*;
public class DroidPhysX {
    public static class Vetor3D {
        public double x, y, z;
        public Vetor3D(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
        public void somar(Vetor3D v, double s) { x += v.x * s; y += v.y * s; z += v.z * s; }
    }
    public static class Quaternio {
        public double w = 1, x = 0, y = 0, z = 0;
        public void integrar(Vetor3D wAng, double dt) {
            double hz = wAng.z * dt * 0.5, nw = w - z * hz, nz = z + w * hz;
            double len = Math.sqrt(nw*nw + nz*nz);
            if (len > 1e-9) { w = nw / len; z = nz / len; }
        }
        public double grausZ() { return Math.toDegrees(2.0 * Math.atan2(z, w)); }
        public double radZ() { return 2.0 * Math.atan2(z, w); }
    }
    public static class BlocoVoxel {
        public int bx, by, bz; public double massa, res;
        public BlocoVoxel(int bx, int by, int bz, double m, double r) { this.bx=bx; this.by=by; this.bz=bz; this.massa=m; this.res=r; }
    }
    public static class CorpoRigido {
        public String nome;
        public Vetor3D pos, vel = new Vetor3D(0,0,0), tam, velAng = new Vetor3D(0,0,0);
        public Quaternio ori = new Quaternio();
        public double massa = 1.0, invMassa = 1.0, invInercia = 1.0, elast, atrito, cmX = 0.5, cmY = 0.5;
        public boolean estatico;
        public List<BlocoVoxel> blocos = new ArrayList<>();
        public CorpoRigido(String n, double x, double y, double z, double tx, double ty, double tz, double e, double a, boolean est) {
            nome = n; pos = new Vetor3D(x,y,z); tam = new Vetor3D(tx,ty,tz); elast = e; atrito = a; estatico = est; recalc();
        }
        public void addBloco(int bx, int by, int bz, double m, double r) {
            blocos.add(new BlocoVoxel(bx, by, bz, m, r));
            double tot = 0, sx = 0, sy = 0, ip = 0;
            for (BlocoVoxel b : blocos) { tot += b.massa; sx += (b.bx + 0.5) * b.massa; sy += (b.by + 0.5) * b.massa; }
            massa = Math.max(0.05, tot); cmX = 0.5; cmY = 0.5;
            for (BlocoVoxel b : blocos) { double dx = (b.bx + 0.5) - cmX, dy = (b.by + 0.5) - cmY; ip += b.massa * (dx*dx + dy*dy + 1.0/6.0); }
            invMassa = estatico ? 0 : 1.0 / massa; invInercia = estatico ? 0 : 1.0 / Math.max(0.05, ip);
        }
        public void recalc() {
            if (estatico) { invMassa = 0; invInercia = 0; return; }
            invMassa = 1.0 / Math.max(0.05, massa);
            invInercia = 1.0 / Math.max(0.05, (1.0 / 6.0) * massa * (tam.x*tam.x + tam.y*tam.y));
        }
        public double[][] cantos() {
            double r = ori.radZ(), c = Math.cos(r), s = Math.sin(r);
            if (blocos.size() > 1) {
                double minX = 999, maxX = -999, minY = 999, maxY = -999;
                for (BlocoVoxel b : blocos) {
                    if (b.bx < minX) minX = b.bx; if (b.bx + 1 > maxX) maxX = b.bx + 1;
                    if (b.by < minY) minY = b.by; if (b.by + 1 > maxY) maxY = b.by + 1;
                }
                double[][] d = {{minX-cmX,minY-cmY},{maxX-cmX,minY-cmY},{maxX-cmX,maxY-cmY},{minX-cmX,maxY-cmY}}, out = new double[4][2];
                for (int i = 0; i < 4; i++) { out[i][0] = pos.x + d[i][0]*c - d[i][1]*s; out[i][1] = pos.y + d[i][0]*s + d[i][1]*c; }
                return out;
            }
            double hx = tam.x * 0.5, hy = tam.y * 0.5;
            double[][] d = {{-hx,-hy},{hx,-hy},{hx,hy},{-hx,hy}}, out = new double[4][2];
            for (int i = 0; i < 4; i++) { out[i][0] = pos.x + d[i][0]*c - d[i][1]*s; out[i][1] = pos.y + d[i][0]*s + d[i][1]*c; }
            return out;
        }
    }
    private List<CorpoRigido> corpos = new ArrayList<>();
    private double nivelAgua = -999.0;
    public void ativarOceano(double n) { nivelAgua = n; }
    public void addCorpo(CorpoRigido c) { corpos.add(c); }
    public List<CorpoRigido> getCorpos() { return corpos; }
    public void explodir(double ex, double ey, double raio, double forca) {
        for (CorpoRigido c : corpos) {
            if (c.estatico) continue;
            double dx = c.pos.x - ex, dy = (c.pos.y - ey) + 0.6, dist = Math.sqrt(dx*dx + dy*dy);
            if (dist < raio) {
                double fator = (1.0 - dist / raio) * forca * Math.min(1.5, c.invMassa + 0.35);
                c.vel.x += Math.max(0.4, dx / Math.max(0.4, dist)) * fator * 1.35;
                c.vel.y += Math.max(0.35, dy / Math.max(0.4, dist)) * fator * 0.95;
                double giro = ((c.pos.y - ey) - (c.pos.x - ex) * 0.4) * fator * 0.65;
                c.velAng.z = Math.max(-6.5, Math.min(6.5, c.velAng.z + giro));
            }
        }
    }
    public void atualizar(double dtTotal) {
        int sub = 20; double dt = dtTotal / sub;
        for (int s = 0; s < sub; s++) {
            for (CorpoRigido c : corpos) {
                if (c.estatico) continue;
                c.vel.y -= 9.81 * dt;
                c.vel.x *= (1.0 - 0.2 * dt);
                c.velAng.z *= (1.0 - 0.5 * dt);
                if (nivelAgua > -900 && c.pos.y < nivelAgua) {
                    c.vel.y += 14.0 * c.invMassa * dt;
                    c.vel.x *= (1.0 - 2.0 * dt); c.vel.y *= (1.0 - 3.0 * dt); c.velAng.z *= (1.0 - 3.0 * dt);
                }
                c.pos.somar(c.vel, dt); c.ori.integrar(c.velAng, dt);
                double[][] pts = c.cantos();
                double minY = 999, sx = 0; int cnt = 0;
                for (double[] p : pts) if (p[1] <= 0.0) { if (p[1] < minY) minY = p[1]; sx += p[0]; cnt++; }
                if (cnt > 0) {
                    c.pos.y -= minY;
                    double rx = (sx / cnt) - c.pos.x, vcy = c.vel.y + c.velAng.z * rx;
                    if (vcy < 0) {
                        double eEf = Math.abs(vcy) < 0.85 ? 0.0 : c.elast; double jn = -(1.0 + eEf) * vcy / (c.invMassa + rx * rx * c.invInercia);
                        c.vel.y += jn * c.invMassa; c.velAng.z += rx * jn * c.invInercia;
                        double jt = Math.max(-c.atrito * jn, Math.min(c.atrito * jn, -c.vel.x / (c.invMassa + 0.25 * c.invInercia)));
                        c.vel.x += jt * c.invMassa; c.velAng.z += 0.5 * jt * c.invInercia;
                    }
                    if (cnt >= 2 && Math.abs(c.velAng.z) < 0.5) c.velAng.z *= 0.8;
                }
            }
            for (int it = 0; it < 4; it++)
                for (int i = 0; i < corpos.size(); i++)
                    for (int j = i + 1; j < corpos.size(); j++) colidirSAT(corpos.get(i), corpos.get(j));
        }
    }
    private void colidirSAT(CorpoRigido a, CorpoRigido b) {
        if (a.estatico && b.estatico) return;
        double[][] ca = a.cantos(), cb = b.cantos();
        double ra = a.ori.radZ(), rb = b.ori.radZ();
        double[][] eixos = {{Math.cos(ra), Math.sin(ra)}, {-Math.sin(ra), Math.cos(ra)}, {Math.cos(rb), Math.sin(rb)}, {-Math.sin(rb), Math.cos(rb)}};
        double menorPen = 999.0, nx = 0, ny = 0;
        for (double[] e : eixos) {
            double minA = 999, maxA = -999, minB = 999, maxB = -999;
            for (double[] p : ca) { double pr = p[0]*e[0] + p[1]*e[1]; if (pr < minA) minA = pr; if (pr > maxA) maxA = pr; }
            for (double[] p : cb) { double pr = p[0]*e[0] + p[1]*e[1]; if (pr < minB) minB = pr; if (pr > maxB) maxB = pr; }
            double pen = Math.min(maxA, maxB) - Math.max(minA, minB);
            if (pen <= 0) return;
            if (pen < menorPen) { menorPen = pen; nx = e[0]; ny = e[1]; }
        }
        if ((b.pos.x - a.pos.x)*nx + (b.pos.y - a.pos.y)*ny < 0) { nx = -nx; ny = -ny; }
        double invM = a.invMassa + b.invMassa; if (invM <= 0) return;
        double corr = Math.max(0.0, menorPen - 0.005) * 0.25 / invM;
        a.pos.x -= nx * corr * a.invMassa; a.pos.y -= ny * corr * a.invMassa;
        b.pos.x += nx * corr * b.invMassa; b.pos.y += ny * corr * b.invMassa;
        double sx = 0, sy = 0; int cnt = 0;
        for (double[] p : ca) if ((p[0]-b.pos.x)*nx + (p[1]-b.pos.y)*ny > 0) { sx += p[0]; sy += p[1]; cnt++; }
        for (double[] p : cb) if ((p[0]-a.pos.x)*(-nx) + (p[1]-a.pos.y)*(-ny) > 0) { sx += p[0]; sy += p[1]; cnt++; }
        double cx = cnt > 0 ? sx / cnt : (a.pos.x + b.pos.x) * 0.5, cy = cnt > 0 ? sy / cnt : (a.pos.y + b.pos.y) * 0.5;
        double rax = cx - a.pos.x, ray = cy - a.pos.y, rbx = cx - b.pos.x, rby = cy - b.pos.y;
        double rvx = (b.vel.x - b.velAng.z * rby) - (a.vel.x - a.velAng.z * ray);
        double rvy = (b.vel.y + b.velAng.z * rbx) - (a.vel.y + a.velAng.z * rax);
        double vn = rvx * nx + rvy * ny;
        if (vn < 0) {
            double rnA = rax * ny - ray * nx, rnB = rbx * ny - rby * nx;
            double j = -(1.0 + Math.min(a.elast, b.elast)) * vn / (invM + rnA*rnA*a.invInercia + rnB*rnB*b.invInercia);
            a.vel.x -= j*nx*a.invMassa; a.vel.y -= j*ny*a.invMassa; a.velAng.z -= rnA*j*a.invInercia;
            b.vel.x += j*nx*b.invMassa; b.vel.y += j*ny*b.invMassa; b.velAng.z += rnB*j*b.invInercia;
            double tx = -ny, ty = nx, vt = rvx * tx + rvy * ty;
            double rtA = rax * ty - ray * tx, rtB = rbx * ty - rby * tx, fric = Math.min(a.atrito, b.atrito);
            double jt = Math.max(-fric*j, Math.min(fric*j, -vt / (invM + rtA*rtA*a.invInercia + rtB*rtB*b.invInercia)));
            a.vel.x -= jt*tx*a.invMassa; a.vel.y -= jt*ty*a.invMassa; a.velAng.z -= rtA*jt*a.invInercia;
            b.vel.x += jt*tx*b.invMassa; b.vel.y += jt*ty*b.invMassa; b.velAng.z += rtB*jt*b.invInercia;
        }
    }
}
