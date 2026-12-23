/*
  Orchestrator "Kirim Bundel SatuSehat" — kirim resource klinis turunan untuk 1 kunjungan.
  Idempoten (cek tabel tracking yang sama dgn sender individual).
  Prasyarat: Encounter sudah terkirim (satu_sehat_encounter.id_encounter).
  Disediakan per-resource (kirimCondition/kirimProcedure) + kirimBundel (semua).
  By Mas Elkhanza
 */
package bridging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fungsi.koneksiDB;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

public final class SatuSehatBundelHelper {

    private static final ObjectMapper mapper = new ObjectMapper();
    private SatuSehatBundelHelper() {}

    private static String esc(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\""); }

    private static String[] snomedCategoryForIcd9(String code) {
        if (code == null || code.length() < 2) return new String[]{"103693007","Diagnostic procedure"};
        try {
            int chap = Integer.parseInt(code.substring(0,2));
            if (chap <= 86) return new String[]{"387713003","Surgical procedure"};
            if (chap <= 89) return new String[]{"103693007","Diagnostic procedure"};
            return new String[]{"277132007","Therapeutic procedure"};
        } catch (NumberFormatException e) { return new String[]{"103693007","Diagnostic procedure"}; }
    }

    static String post(ApiSatuSehat api, String link, String resourceType, String json, StringBuilder log) {
        if (log != null) {
            log.append("<div style='background:#f6f6f6;border:1px solid #e0e0e0;padding:3px;margin:3px 0;"
                    + "font-family:monospace;font-size:9px;color:#444'>&rarr; POST /").append(resourceType).append("<br>")
               .append(json.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")).append("</div>");
        }
        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            h.add("Authorization", "Bearer " + api.TokenSatuSehat());
            System.out.println("BUNDEL URL : " + link + "/" + resourceType);
            System.out.println("BUNDEL REQ : " + json);
            HttpEntity req = new HttpEntity(json, h);
            String resp = api.getRest().exchange(link + "/" + resourceType, HttpMethod.POST, req, String.class).getBody();
            System.out.println("BUNDEL RESP : " + resp);
            JsonNode id = mapper.readTree(resp).path("id");
            return id == null ? "" : id.asText();
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            System.out.println("BUNDEL ERR " + resourceType + " : " + e + " => " + e.getResponseBodyAsString());
            if (log != null) {
                String resp = e.getResponseBodyAsString();
                if (resp != null && resp.length() > 600) resp = resp.substring(0, 600) + "...";
                log.append("&nbsp;&nbsp;<font color='red'>↳ Respon server (" + resourceType + "): " + esc(resp == null ? e.toString() : resp).replace("<", "&lt;") + "</font><br>");
            }
        } catch (Exception e) { System.out.println("BUNDEL ERR " + resourceType + " : " + e); }
        return "";
    }

    /** Konteks kunjungan: [0]idEncounter [1]nik [2]nama [3]status [4]tglIso [5]idP. null bila belum siap. */
    private static String[] resolveCtx(Connection kon, ApiSatuSehat api, SatuSehatCekNIK cek, String noRawat, StringBuilder log) {
        String idEnc="", noRm="", nik="", nama="", status="", tglIso="";
        try (PreparedStatement ps = kon.prepareStatement(
                "select ifnull(se.id_encounter,'') id_encounter, rp.no_rkm_medis, ifnull(p.no_ktp,'') no_ktp, p.nm_pasien, rp.status_lanjut, "
              + "concat(rp.tgl_registrasi,'T',rp.jam_reg,'+07:00') tgl "
              + "from reg_periksa rp join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
              + "left join satu_sehat_encounter se on se.no_rawat=rp.no_rawat where rp.no_rawat=?")) {
            ps.setString(1, noRawat);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                idEnc=rs.getString("id_encounter"); noRm=rs.getString("no_rkm_medis"); nik=rs.getString("no_ktp");
                nama=rs.getString("nm_pasien"); status=rs.getString("status_lanjut"); tglIso=rs.getString("tgl");
            }
            rs.close();
        } catch (Exception e) { log.append("&nbsp;&nbsp;<font color='red'>✗ Error data kunjungan: "+esc(e.toString())+"</font><br>"); return null; }
        if (idEnc==null || idEnc.isEmpty()) { log.append("&nbsp;&nbsp;<font color='red'>✗ Encounter belum dikirim — kirim Encounter dulu.</font><br>"); return null; }
        String idP = cek.resolvePatientIHS(noRawat, noRm, nik, nama);
        if (idP==null || idP.isEmpty()) {
            String errDetail = (cek.lastErrorCreatePatient != null && !cek.lastErrorCreatePatient.trim().isEmpty())
                    ? " (" + esc(cek.lastErrorCreatePatient.trim()) + ")"
                    : " (NIK " + esc(nik) + ")";
            log.append("&nbsp;&nbsp;<font color='red'>✗ IHS Patient tidak ditemukan" + errDetail + ".</font><br>");
            return null;
        }
        return new String[]{idEnc, nik, nama, status, tglIso, idP};
    }

    /** IHS Patient bayi dari satu_sehat_bayi_baru_lahir; "" bila tidak ada atau tabelnya belum dibuat. */
    private static String ihsBayi(Connection kon, String noRawat) {
        try (PreparedStatement ps = kon.prepareStatement("select ifnull(ihs_bayi,'') from satu_sehat_bayi_baru_lahir where no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getString(1) : ""; }
        } catch (Exception e) { return ""; }
    }

    /** Kirim Encounter (kalau belum ada). class by kategori: IGD=EMER, Ranap=IMP, Ralan=AMB.
     *  Catatan: versi ringkas tanpa location/episodeOfCare — untuk Encounter lengkap pakai form "Kirim Encounter Satu Sehat". */
    public static int kirimEncounter(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb(); ApiSatuSehat api = new ApiSatuSehat(); SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link; try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link=""; }
        try {
            try (PreparedStatement c = kon.prepareStatement("select ifnull(id_encounter,'') id from satu_sehat_encounter where no_rawat=?")) {
                c.setString(1, noRawat); ResultSet r = c.executeQuery();
                if (r.next() && !r.getString("id").isEmpty()) { log.append("&nbsp;&nbsp;<i>Encounter sudah terkirim.</i><br>"); r.close(); return 0; }
                r.close();
            }
            String nik="", nama="", status="", kdpoli="", startUtc="", ktpDok="", nmDok="";
            try (PreparedStatement p = kon.prepareStatement(
                    "select ifnull(p.no_ktp,'') nik, p.nm_pasien, rp.status_lanjut, rp.kd_poli, "
                  + "concat(rp.tgl_registrasi,'T',rp.jam_reg,'+07:00') mulai, "
                  + "ifnull(pg.no_ktp,'') ktpdok, ifnull(dr.nm_dokter,'') nmdok "
                  + "from reg_periksa rp join pasien p on p.no_rkm_medis=rp.no_rkm_medis "
                  + "left join dokter dr on dr.kd_dokter=rp.kd_dokter "
                  + "left join pegawai pg on pg.nik=rp.kd_dokter where rp.no_rawat=?")) {
                p.setString(1, noRawat); ResultSet r = p.executeQuery();
                if (r.next()) { nik=r.getString("nik"); nama=r.getString("nm_pasien"); status=r.getString("status_lanjut");
                    kdpoli=r.getString("kd_poli"); startUtc=fungsi.IsoTime.toUtc(r.getString("mulai")); ktpDok=r.getString("ktpdok"); nmDok=r.getString("nmdok"); }
                r.close();
            }
            String idP = cek.tampilIDPasien(nik);
            if (idP==null || idP.isEmpty()) { log.append("&nbsp;&nbsp;<font color='red'>✗ IHS Patient tidak ditemukan (NIK "+esc(nik)+").</font><br>"); return 0; }
            String idDok = ktpDok.isEmpty()?"":cek.tampilIDParktisi(ktpDok); if (idDok==null) idDok="";
            boolean isIGD = "IGDK".equalsIgnoreCase(kdpoli), isRanap = "Ranap".equals(status);
            String cc = isIGD?"EMER":(isRanap?"IMP":"AMB"), cd = isIGD?"emergency":(isRanap?"inpatient encounter":"ambulatory");
            String participant = idDok.isEmpty()?"":
                "\"participant\":[{\"type\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ParticipationType\",\"code\":\"ATND\",\"display\":\"attender\"}]}],"
                + "\"individual\":{\"reference\":\"Practitioner/"+idDok+"\",\"display\":\""+esc(nmDok)+"\"}}],";
            String json = "{\"resourceType\":\"Encounter\",\"status\":\"arrived\","
                + "\"class\":{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\":\""+cc+"\",\"display\":\""+cd+"\"},"
                + "\"subject\":{\"reference\":\"Patient/"+idP+"\",\"display\":\""+esc(nama)+"\"},"
                + participant
                + "\"period\":{\"start\":\""+startUtc+"\"},"
                + "\"statusHistory\":[{\"status\":\"arrived\",\"period\":{\"start\":\""+startUtc+"\"}}],"
                + "\"serviceProvider\":{\"reference\":\"Organization/"+koneksiDB.IDSATUSEHAT()+"\"},"
                + "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/encounter/"+koneksiDB.IDSATUSEHAT()+"\",\"value\":\""+esc(noRawat)+"\"}]}";
            String id = post(api, link, "Encounter", json, log);
            if (!id.isEmpty()) {
                try (PreparedStatement w = kon.prepareStatement("replace into satu_sehat_encounter (no_rawat,id_encounter) values (?,?)")) {
                    w.setString(1, noRawat); w.setString(2, id); w.executeUpdate();
                } catch (Exception se) {
                    log.append("&nbsp;&nbsp;<font color='red'>⚠ Encounter TERKIRIM ke SatuSehat (ID "+id+") tetapi GAGAL dicatat lokal: "+esc(se.toString())+" — JANGAN dikirim ulang, catat ID ini.</font><br>");
                }
                log.append("&nbsp;&nbsp;<font color='green'>✓ Encounter ("+cc+") terkirim</font><br>"); return 1;
            }
            log.append("&nbsp;&nbsp;<font color='red'>✗ Encounter gagal</font><br>"); return 0;
        } catch (Exception e) { log.append("&nbsp;&nbsp;<font color='red'>✗ "+esc(e.toString())+"</font><br>"); return 0; }
    }

    /** Kirim semua Condition (diagnosa_pasien) yang belum terkirim. Return jumlah terkirim. */
    public static int kirimCondition(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb(); ApiSatuSehat api = new ApiSatuSehat(); SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link; try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link=""; }
        String[] ctx = resolveCtx(kon, api, cek, noRawat, log); if (ctx==null) return 0;
        String idEnc=ctx[0], nama=ctx[2], status=ctx[3], idP=ctx[5];
        int sent=0;
        try (PreparedStatement ps = kon.prepareStatement(
                "select dp.kd_penyakit, dp.status stt, ifnull(pny.nm_penyakit,'') nm, rp.tgl_registrasi, rp.jam_reg from diagnosa_pasien dp "
              + "inner join reg_periksa rp on rp.no_rawat=dp.no_rawat "
              + "left join penyakit pny on pny.kd_penyakit=dp.kd_penyakit where dp.no_rawat=? "
              + "and not exists (select 1 from satu_sehat_condition sc where sc.no_rawat=dp.no_rawat and sc.kd_penyakit=dp.kd_penyakit and sc.status=dp.status and sc.id_condition is not null and sc.id_condition<>'') "
              + "order by dp.prioritas")) {
            ps.setString(1, noRawat);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String icd=rs.getString("kd_penyakit"), disp=rs.getString("nm"), sttDiag=rs.getString("stt");
                String tglReg=rs.getString("tgl_registrasi")==null?"":rs.getString("tgl_registrasi").trim();
                String jamReg=rs.getString("jam_reg")==null?"":rs.getString("jam_reg").trim();
                String tglIso=tglReg.length()>=10?tglReg.substring(0,10)+"T"+(jamReg.length()>=8?jamReg.substring(0,8):"00:00:00")+"+07:00":"";
                String tglJson=tglIso.isEmpty()?"":",\"onsetDateTime\":\""+tglIso+"\",\"recordedDate\":\""+tglIso+"\"";
                String json = "{\"resourceType\":\"Condition\","
                    + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                    + "\"verificationStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-ver-status\",\"code\":\"confirmed\",\"display\":\"Confirmed\"}]},"
                    + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"encounter-diagnosis\",\"display\":\"Encounter Diagnosis\"}]}],"
                    + "\"code\":{\"coding\":[{\"system\":\"http://hl7.org/fhir/sid/icd-10\",\"code\":\""+esc(icd)+"\",\"display\":\""+esc(disp)+"\"}]},"
                    + "\"subject\":{\"reference\":\"Patient/"+idP+"\",\"display\":\""+esc(nama)+"\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/"+idEnc+"\"}"
                    + tglJson + "}";
                String id = post(api, link, "Condition", json, log);
                if (!id.isEmpty()) {
                    try (PreparedStatement w = kon.prepareStatement("replace into satu_sehat_condition (no_rawat,kd_penyakit,status,id_condition) values (?,?,?,?)")) {
                        w.setString(1,noRawat); w.setString(2,icd); w.setString(3,sttDiag); w.setString(4,id); w.executeUpdate();
                    } catch (Exception se) {
                        log.append("&nbsp;&nbsp;<font color='red'>⚠ Condition "+esc(icd)+" TERKIRIM ke SatuSehat (ID "+id+") tetapi GAGAL dicatat lokal: "+esc(se.toString())+" — JANGAN dikirim ulang, catat ID ini.</font><br>");
                    }
                    sent++; log.append("&nbsp;&nbsp;<font color='green'>✓ Condition "+esc(icd)+" — "+esc(disp)+"</font><br>");
                } else log.append("&nbsp;&nbsp;<font color='red'>✗ Condition "+esc(icd)+" gagal</font><br>");
            }
            rs.close();
        } catch (Exception e) { log.append("&nbsp;&nbsp;<font color='red'>✗ "+esc(e.toString())+"</font><br>"); }
        if (sent==0) log.append("&nbsp;&nbsp;<i>Tidak ada Condition baru.</i><br>");
        return sent;
    }

    /** Kirim semua Procedure (prosedur_pasien) yang belum terkirim. Return jumlah terkirim. */
    public static int kirimProcedure(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb(); ApiSatuSehat api = new ApiSatuSehat(); SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link; try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link=""; }
        String[] ctx = resolveCtx(kon, api, cek, noRawat, log); if (ctx==null) return 0;
        String idEnc=ctx[0], nama=ctx[2], status=ctx[3], tglIso=ctx[4], idP=ctx[5];
        int sent=0;
        try (PreparedStatement ps = kon.prepareStatement(
                "select pp.kode, pp.status stt, ifnull(i9.deskripsi_panjang,'') nm from prosedur_pasien pp "
              + "left join icd9 i9 on i9.kode=pp.kode where pp.no_rawat=? "
              + "and not exists (select 1 from satu_sehat_procedure sp where sp.no_rawat=pp.no_rawat and sp.kode=pp.kode and sp.status=pp.status and sp.id_procedure is not null and sp.id_procedure<>'') "
              + "order by pp.prioritas")) {
            ps.setString(1, noRawat);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String icd9=rs.getString("kode"), disp=rs.getString("nm"), sttPros=rs.getString("stt");
                String[] cat = snomedCategoryForIcd9(icd9);
                String json = "{\"resourceType\":\"Procedure\",\"status\":\"completed\","
                    + "\"category\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\""+cat[0]+"\",\"display\":\""+cat[1]+"\"}]},"
                    + "\"code\":{\"coding\":[{\"system\":\"http://hl7.org/fhir/sid/icd-9-cm\",\"code\":\""+esc(icd9)+"\",\"display\":\""+esc(disp)+"\"}]},"
                    + "\"subject\":{\"reference\":\"Patient/"+idP+"\",\"display\":\""+esc(nama)+"\"},"
                    + "\"encounter\":{\"reference\":\"Encounter/"+idEnc+"\"},"
                    + "\"performedDateTime\":\""+fungsi.IsoTime.toUtc(tglIso)+"\","
                    + "\"performer\":[{\"actor\":{\"reference\":\"Organization/"+koneksiDB.IDSATUSEHAT()+"\"}}]}";
                String id = post(api, link, "Procedure", json, log);
                if (!id.isEmpty()) {
                    try (PreparedStatement w = kon.prepareStatement("replace into satu_sehat_procedure (no_rawat,kode,status,id_procedure) values (?,?,?,?)")) {
                        w.setString(1,noRawat); w.setString(2,icd9); w.setString(3,sttPros); w.setString(4,id); w.executeUpdate();
                    } catch (Exception se) {
                        log.append("&nbsp;&nbsp;<font color='red'>⚠ Procedure "+esc(icd9)+" TERKIRIM ke SatuSehat (ID "+id+") tetapi GAGAL dicatat lokal: "+esc(se.toString())+" — JANGAN dikirim ulang, catat ID ini.</font><br>");
                    }
                    sent++; log.append("&nbsp;&nbsp;<font color='green'>✓ Procedure "+esc(icd9)+" — "+esc(disp)+"</font><br>");
                } else log.append("&nbsp;&nbsp;<font color='red'>✗ Procedure "+esc(icd9)+" gagal</font><br>");
            }
            rs.close();
        } catch (Exception e) { log.append("&nbsp;&nbsp;<font color='red'>✗ "+esc(e.toString())+"</font><br>"); }
        if (sent==0) log.append("&nbsp;&nbsp;<i>Tidak ada Procedure baru.</i><br>");
        return sent;
    }

    private static String occUtc(String tgl, String jam) {
        try { return fungsi.IsoTime.toUtc(tgl + "T" + (jam==null||jam.isEmpty()?"00:00:00":jam) + "+07:00"); }
        catch (Exception e) { return ""; }
    }

    /** Satu baris tagihan untuk Bundle billing. */
    private static final class Line {
        String system, code, display, performerIHS="", occ, srcTable, keyCode, tgl="", jam="", prakKey="";
        int qty=1; long unit=0, total=0;
    }

    private static void addLines(Connection kon, java.util.List<Line> out, String sql, String noRawat,
            boolean kptl, boolean withPerformer, SatuSehatCekNIK cek, String srcTable) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            ResultSet r = ps.executeQuery();
            while (r.next()) {
                Line ln = new Line();
                ln.srcTable = srcTable;
                if (kptl) {
                    ln.system = "http://terminology.kemkes.go.id/CodeSystem/kptl";
                    ln.code = r.getString("code"); ln.display = r.getString("disp");
                    ln.qty = 1; ln.unit = (long) r.getDouble("biaya"); ln.total = ln.unit;
                    ln.tgl = r.getString("tgl"); ln.jam = r.getString("jam");
                    ln.keyCode = r.getString("kj"); ln.prakKey = r.getString("prak")==null?"":r.getString("prak");
                    if (withPerformer) {
                        String ktp = r.getString("ktpdok");
                        if (ktp != null && !ktp.isEmpty()) { String id = cek.tampilIDParktisi(ktp); if (id!=null) ln.performerIHS = id; }
                    }
                } else { // obat/alkes (KFA)
                    ln.system = r.getString("sys"); ln.code = r.getString("code"); ln.display = r.getString("disp");
                    ln.qty = r.getInt("jml"); if (ln.qty<=0) ln.qty=1;
                    ln.total = (long) r.getDouble("total"); ln.unit = ln.total/ln.qty;
                    ln.tgl = r.getString("tgl"); ln.jam = r.getString("jam"); ln.keyCode = r.getString("kode_brng");
                }
                ln.occ = occUtc(ln.tgl, ln.jam);
                if (ln.code != null && !ln.code.isEmpty()) out.add(ln);
            }
            r.close();
        } catch (Exception e) { System.out.println("addLines ("+srcTable+") err: "+e); }
    }

    /** Kirim BILLING sbg transaction Bundle (ChargeItem+Account+Invoice) lalu PATCH Encounter (tautkan account).
     *  Sumber: tindakan(dr/pr ralan&ranap), lab, radiologi -> KPTL; obat/alkes (resep ralan + detail_pemberian_obat ranap) -> KFA.
     *  Coverage disertakan hanya bila ada satu_sehat_coverage utk pasien. Return jumlah ChargeItem terkirim. */
    public static int kirimBillingBundle(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb(); ApiSatuSehat api = new ApiSatuSehat(); SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link; try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link=""; }
        String[] ctx = resolveCtx(kon, api, cek, noRawat, log); if (ctx==null) return 0;
        String idEnc=ctx[0], nama=ctx[2], tglIso=ctx[4], idP=ctx[5];
        String org; try { org = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { org=""; }

        // no_rkm_medis + coverage (opsional)
        String noRm="", idCoverage="";
        try (PreparedStatement p = kon.prepareStatement("select no_rkm_medis from reg_periksa where no_rawat=?")) {
            p.setString(1, noRawat); ResultSet r=p.executeQuery(); if (r.next()) noRm=r.getString(1); r.close();
        } catch (Exception e) {}
        if (!noRm.isEmpty()) {
            try (PreparedStatement p = kon.prepareStatement("select ifnull(id_coverage,'') id from satu_sehat_coverage where no_rkm_medis=?")) {
                p.setString(1, noRm); ResultSet r=p.executeQuery(); if (r.next()) idCoverage=r.getString("id"); r.close();
            } catch (Exception e) {}
        }

        // Kumpulkan semua baris tagihan
        java.util.List<Line> lines = new java.util.ArrayList<>();
        // tindakan dokter (ralan & ranap)
        for (String src : new String[]{"rawat_jl_dr","rawat_inap_dr"}) {
            String sumber = src.contains("inap") ? "Ranap" : "Ralan";
            addLines(kon, lines,
                "select mk.kode_kptl code, mk.nama_kptl disp, t.biaya_rawat biaya, t.tgl_perawatan tgl, t.jam_rawat jam, "
              + "ifnull(pg.no_ktp,'') ktpdok, t.kd_jenis_prw kj, t.kd_dokter prak from "+src+" t "
              + "inner join satu_sehat_mapping_tindakan mk on mk.kd_jenis_prw=t.kd_jenis_prw and mk.sumber='"+sumber+"' "
              + "left join pegawai pg on pg.nik=t.kd_dokter where t.no_rawat=?",
                noRawat, true, true, cek, src);
        }
        // tindakan petugas (ralan & ranap) - tanpa performer
        for (String src : new String[]{"rawat_jl_pr","rawat_inap_pr"}) {
            String sumber = src.contains("inap") ? "Ranap" : "Ralan";
            addLines(kon, lines,
                "select mk.kode_kptl code, mk.nama_kptl disp, t.biaya_rawat biaya, t.tgl_perawatan tgl, t.jam_rawat jam, "
              + "'' ktpdok, t.kd_jenis_prw kj, t.nip prak from "+src+" t "
              + "inner join satu_sehat_mapping_tindakan mk on mk.kd_jenis_prw=t.kd_jenis_prw and mk.sumber='"+sumber+"' "
              + "where t.no_rawat=?",
                noRawat, true, false, cek, src);
        }
        // lab
        addLines(kon, lines,
            "select mk.kode_kptl code, mk.nama_kptl disp, t.biaya biaya, t.tgl_periksa tgl, t.jam jam, "
          + "ifnull(pg.no_ktp,'') ktpdok, t.kd_jenis_prw kj, t.kd_dokter prak from periksa_lab t "
          + "inner join satu_sehat_mapping_tindakan mk on mk.kd_jenis_prw=t.kd_jenis_prw "
          + "left join pegawai pg on pg.nik=t.kd_dokter where t.no_rawat=?",
            noRawat, true, true, cek, "periksa_lab");
        // radiologi
        addLines(kon, lines,
            "select mk.kode_kptl code, mk.nama_kptl disp, t.biaya biaya, t.tgl_periksa tgl, t.jam jam, "
          + "ifnull(pg.no_ktp,'') ktpdok, t.kd_jenis_prw kj, t.kd_dokter prak from periksa_radiologi t "
          + "inner join satu_sehat_mapping_tindakan mk on mk.kd_jenis_prw=t.kd_jenis_prw "
          + "left join pegawai pg on pg.nik=t.kd_dokter where t.no_rawat=?",
            noRawat, true, true, cek, "periksa_radiologi");
        // obat/alkes ralan (resep)
        addLines(kon, lines,
            "select mo.obat_code code, mo.obat_system sys, mo.obat_display disp, (db.ralan*rd.jml) total, rd.jml jml, "
          + "r.tgl_perawatan tgl, r.jam jam, rd.kode_brng kode_brng from resep_obat r "
          + "inner join resep_dokter rd on rd.no_resep=r.no_resep "
          + "inner join databarang db on db.kode_brng=rd.kode_brng "
          + "inner join satu_sehat_mapping_obat mo on mo.kode_brng=rd.kode_brng where r.no_rawat=?",
            noRawat, false, false, cek, "resep_obat");
        // obat/alkes ranap (detail_pemberian_obat)
        addLines(kon, lines,
            "select mo.obat_code code, mo.obat_system sys, mo.obat_display disp, d.total total, d.jml jml, "
          + "d.tgl_perawatan tgl, d.jam jam, d.kode_brng kode_brng from detail_pemberian_obat d "
          + "inner join satu_sehat_mapping_obat mo on mo.kode_brng=d.kode_brng where d.no_rawat=?",
            noRawat, false, false, cek, "detail_pemberian_obat");

        if (lines.isEmpty()) { log.append("&nbsp;&nbsp;<i>Tidak ada item tagihan ter-mapping (KPTL/KFA) utk no.rawat ini.</i><br>"); return 0; }

        // Rakit transaction Bundle: [0]Account, [1..n]ChargeItem, [n+1]Invoice
        long totalNet = 0; for (Line l : lines) totalNet += l.total;
        StringBuilder e = new StringBuilder();
        // Account (urn:uuid:acct)
        String cov = idCoverage.isEmpty() ? "" :
            "\"coverage\":[{\"coverage\":{\"reference\":\"Coverage/"+idCoverage+"\"},\"priority\":1}],";
        e.append("{\"fullUrl\":\"urn:uuid:acct\",\"resource\":{\"resourceType\":\"Account\",\"status\":\"active\","
          + "\"type\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/v3-ActCode\",\"code\":\"PBILLACCT\",\"display\":\"patient billing account\"}],\"text\":\"patient\"},"
          + "\"name\":\"Akun Billing Pasien\",\"subject\":[{\"reference\":\"Patient/"+idP+"\",\"display\":\""+esc(nama)+"\"}],"
          + "\"servicePeriod\":{\"start\":\""+fungsi.IsoTime.toUtc(tglIso)+"\"},"+cov
          + "\"owner\":{\"reference\":\"Organization/"+org+"\"},\"description\":\"Akun Billing Pasien\","
          + "\"guarantor\":[{\"party\":{\"reference\":\"Patient/"+idP+"\"},\"period\":{\"start\":\""+fungsi.IsoTime.toUtc(tglIso)+"\"}}]},"
          + "\"request\":{\"method\":\"POST\",\"url\":\"Account\"}}");
        // ChargeItems
        StringBuilder invLines = new StringBuilder();
        for (int i=0;i<lines.size();i++) {
            Line l = lines.get(i);
            String perf = l.performerIHS.isEmpty() ? "" :
                "\"performer\":[{\"actor\":{\"reference\":\"Practitioner/"+l.performerIHS+"\"}}],";
            e.append(",{\"fullUrl\":\"urn:uuid:ci").append(i).append("\",\"resource\":{\"resourceType\":\"ChargeItem\",\"status\":\"billable\","
              + "\"code\":{\"coding\":[{\"system\":\""+l.system+"\",\"code\":\""+esc(l.code)+"\",\"display\":\""+esc(l.display)+"\"}]},"
              + "\"subject\":{\"reference\":\"Patient/"+idP+"\"},\"context\":{\"reference\":\"Encounter/"+idEnc+"\"},"
              + (l.occ.isEmpty()?"":"\"occurrencePeriod\":{\"start\":\""+l.occ+"\",\"end\":\""+l.occ+"\"},")
              + perf + "\"quantity\":{\"value\":"+l.qty+"},\"account\":[{\"reference\":\"urn:uuid:acct\"}],"
              + "\"extension\":[{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/unitPrice\",\"valueMoney\":{\"value\":"+l.unit+",\"currency\":\"IDR\"}},"
              + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/totalPrice\",\"valueMoney\":{\"value\":"+l.total+",\"currency\":\"IDR\"}}]},"
              + "\"request\":{\"method\":\"POST\",\"url\":\"ChargeItem\"}}");
            invLines.append(i==0?"":",").append("{\"sequence\":").append(i+1).append(",\"chargeItemReference\":{\"reference\":\"urn:uuid:ci").append(i).append("\"},"
              + "\"priceComponent\":[{\"type\":\"surcharge\",\"code\":{\"coding\":[{\"system\":\""+l.system+"\",\"code\":\""+esc(l.code)+"\",\"display\":\""+esc(l.display)+"\"}]},"
              + "\"amount\":{\"value\":"+l.total+",\"currency\":\"IDR\"}}]}");
        }
        // Invoice
        e.append(",{\"fullUrl\":\"urn:uuid:inv\",\"resource\":{\"resourceType\":\"Invoice\",\"status\":\"issued\","
          + "\"subject\":{\"reference\":\"Patient/"+idP+"\"},\"issuer\":{\"reference\":\"Organization/"+org+"\"},"
          + "\"account\":{\"reference\":\"urn:uuid:acct\"},\"lineItem\":["+invLines+"],"
          + "\"totalNet\":{\"value\":"+totalNet+",\"currency\":\"IDR\"}},\"request\":{\"method\":\"POST\",\"url\":\"Invoice\"}}");

        String bundle = "{\"resourceType\":\"Bundle\",\"type\":\"transaction\",\"entry\":["+e+"]}";

        // POST transaction bundle ke base /fhir-r4/v1
        String resp;
        try {
            HttpHeaders h = new HttpHeaders(); h.setContentType(MediaType.APPLICATION_JSON);
            h.add("Authorization", "Bearer " + api.TokenSatuSehat());
            System.out.println("BILLING BUNDLE REQ : " + bundle);
            resp = api.getRest().exchange(link, HttpMethod.POST, new HttpEntity(bundle, h), String.class).getBody();
            System.out.println("BILLING BUNDLE RESP : " + resp);
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            log.append("&nbsp;&nbsp;<font color='red'>✗ Bundle gagal: "+esc(ex.getResponseBodyAsString())+"</font><br>"); return 0;
        } catch (Exception ex) { log.append("&nbsp;&nbsp;<font color='red'>✗ Bundle error: "+esc(ex.toString())+"</font><br>"); return 0; }

        // Parse transaction-response (urutan = urutan request: Account, ChargeItem.., Invoice)
        int sent=0; String idAccount="", idInvoice="";
        try {
            JsonNode entries = mapper.readTree(resp).path("entry");
            if (entries.isArray() && entries.size()>=1) {
                idAccount = entries.get(0).path("response").path("resourceID").asText();
                for (int i=0;i<lines.size() && (i+1)<entries.size();i++) {
                    String cid = entries.get(i+1).path("response").path("resourceID").asText();
                    Line l = lines.get(i);
                    if (!cid.isEmpty()) {
                        sent++;
                        try (PreparedStatement w = kon.prepareStatement(
                            "replace into satu_sehat_chargeitem (no_rawat,kd_jenis_prw,id_chargeitem) values (?,?,?)")) {
                            w.setString(1,noRawat); w.setString(2,l.keyCode); w.setString(3,cid); w.executeUpdate();
                        }
                    }
                }
                int invIdx = lines.size()+1;
                if (invIdx<entries.size()) idInvoice = entries.get(invIdx).path("response").path("resourceID").asText();
            }
        } catch (Exception ex) { log.append("&nbsp;&nbsp;<font color='red'>✗ Parse respon: "+esc(ex.toString())+"</font><br>"); }

        if (!idAccount.isEmpty()) {
            try (PreparedStatement w = kon.prepareStatement("replace into satu_sehat_account (no_rawat,id_account,tgl_kirim) values (?,?,now())")) {
                w.setString(1,noRawat); w.setString(2,idAccount); w.executeUpdate();
            } catch (Exception ex) {}
        }
        if (!idInvoice.isEmpty()) {
            try (PreparedStatement w = kon.prepareStatement("replace into satu_sehat_invoice (no_rawat,id_invoice) values (?,?)")) {
                w.setString(1,noRawat); w.setString(2,idInvoice); w.executeUpdate();
            } catch (Exception ex) {}
        }

        // PATCH Encounter -> tautkan account (JSON-Patch add /account)
        if (!idAccount.isEmpty() && !idEnc.isEmpty()) {
            try {
                HttpHeaders h = new HttpHeaders(); h.setContentType(MediaType.valueOf("application/json-patch+json"));
                h.add("Authorization", "Bearer " + api.TokenSatuSehat());
                String patch = "[{\"op\":\"add\",\"path\":\"/account\",\"value\":[{\"reference\":\"Account/"+idAccount+"\"}]}]";
                api.getRest().exchange(link+"/Encounter/"+idEnc, HttpMethod.valueOf("PATCH"), new HttpEntity(patch, h), String.class);
                log.append("&nbsp;&nbsp;<font color='green'>✓ Encounter ditautkan ke Account</font><br>");
            } catch (Exception ex) { log.append("&nbsp;&nbsp;<font color='orange'>⚠ Account/ChargeItem terkirim tapi PATCH Encounter gagal: "+esc(ex.toString())+"</font><br>"); }
        }

        log.append("&nbsp;&nbsp;<font color='green'>✓ Billing Bundle: "+sent+" ChargeItem, Account="+(idAccount.isEmpty()?"-":idAccount.substring(0,Math.min(8,idAccount.length())))+", Invoice="+(idInvoice.isEmpty()?"-":"ok")+", Total Rp"+totalNet+"</font><br>");
        return sent;
    }

    /** Kirim resource keperawatan (FamilyMemberHistory, Goal, RiskAssessment). Return total terkirim. */
    public static int kirimKeperawatan(String noRawat, StringBuilder log) {
        try {
            Connection kon = koneksiDB.condb();
            fungsi.sekuel seq = new fungsi.sekuel();
            ApiSatuSehat api = new ApiSatuSehat();
            SatuSehatCekNIK cek = new SatuSehatCekNIK();
            String link = koneksiDB.URLFHIRSATUSEHAT();
            SatuSehatKeperawatanHelper.HasilKirim h1 = SatuSehatKeperawatanHelper.kirimFamilyMemberHistory(kon, seq, api, cek, mapper, link, noRawat, "");
            SatuSehatKeperawatanHelper.HasilKirim h2 = SatuSehatKeperawatanHelper.kirimGoal(kon, seq, api, cek, mapper, link, noRawat, "");
            SatuSehatKeperawatanHelper.HasilKirim h3 = SatuSehatKeperawatanHelper.kirimRiskAssessment(kon, seq, api, cek, mapper, link, noRawat, "");
            if (log != null) {
                log.append("&nbsp;&nbsp;FamilyMemberHistory: ").append(h1.terkirim)
                   .append(", Goal: ").append(h2.terkirim)
                   .append(", RiskAssessment: ").append(h3.terkirim).append("<br>");
            }
            return h1.terkirim + h2.terkirim + h3.terkirim;
        } catch (Exception e) {
            if (log != null) log.append("&nbsp;&nbsp;<font color='red'>✗ Keperawatan gagal: ").append(esc(e.toString())).append("</font><br>");
            return 0;
        }
    }

    /** Kirim seluruh resource turunan (v1: Condition + Procedure + ServiceRequest Kontrol/Konsul + Ranap Awal/Diet/MedAdmin + Keperawatan). Return total terkirim. */
    public static int kirimBundel(String noRawat, StringBuilder log) {
        int n = 0;
        log.append("<u>Encounter</u><br>");  n += kirimEncounter(noRawat, log);
        log.append("<u>Condition</u><br>");  n += kirimCondition(noRawat, log);
        log.append("<u>Procedure</u><br>");  n += kirimProcedure(noRawat, log);
        log.append("<u>ServiceRequest Kontrol</u><br>"); n += kirimServiceRequestKontrol(noRawat, log);
        log.append("<u>ServiceRequest Konsultasi Internal</u><br>"); n += kirimServiceRequestKonsultasi(noRawat, log);
        log.append("<u>Pengkajian Awal Ranap</u><br>"); n += kirimPengkajianAwalRanap(noRawat, log);
        log.append("<u>NutritionOrder (Diet Ranap)</u><br>"); n += kirimNutritionOrderRanap(noRawat, log);
        log.append("<u>MedicationAdministration (Pemberian Obat Ranap)</u><br>"); n += kirimMedicationAdministrationRanap(noRawat, log);
        log.append("<u>Resource Ranap Lanjutan (Playbook 02)</u><br>"); n += SatuSehatRanapHelper.kirimSemuaRanap(noRawat, log);
        log.append("<u>Keperawatan (FamilyMemberHistory/Goal/RiskAssessment)</u><br>"); n += kirimKeperawatan(noRawat, log);
        return n;
    }

    public static final String[] IGD_OUTCOME_OPTIONS = {
        "-", "Luka-luka", "False Emergency", "DOA", "Dirujuk", "Pulang Paksa", "Lain-lain"
    };

    /** Cek apakah kunjungan IGD berstatus Dead on Arrival (DOA). */
    public static boolean isIgdDoA(Connection kon, String noRawat) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return false;
        try (PreparedStatement ps = kon.prepareStatement("select is_doa from pasien_mati_smpk where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && "Ya".equalsIgnoreCase(rs.getString(1))) return true;
            }
        } catch (Exception ignored) {}
        try (PreparedStatement ps = kon.prepareStatement(
                "select pm.temp_meninggal from pasien_mati pm "
                + "inner join reg_periksa r on r.no_rkm_medis=pm.no_rkm_medis "
                + "where r.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String tmpt = rs.getString(1);
                    if (tmpt != null && tmpt.toLowerCase().contains("doa")) return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    /** Deteksi awal Outcome IGD dari data SIMRS (DOA, Dirujuk, Pulang Paksa, Luka-luka, False Emergency). */
    public static String resolveIgdOutcomeAuto(Connection kon, String noRawat) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "-";
        if (isIgdDoA(kon, noRawat)) return "DOA";
        try (PreparedStatement ps = kon.prepareStatement("select stts from reg_periksa where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String stts = rs.getString(1);
                    if ("Dirujuk".equalsIgnoreCase(stts)) return "Dirujuk";
                    if ("Batal".equalsIgnoreCase(stts)) return "Pulang Paksa";
                }
            }
        } catch (Exception ignored) {}
        try (PreparedStatement ps = kon.prepareStatement(
                "select dp.kd_penyakit, ifnull(p.nm_penyakit,'') nm from diagnosa_pasien dp "
                + "left join penyakit p on p.kd_penyakit=dp.kd_penyakit where dp.no_rawat=?")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String kd = rs.getString("kd_penyakit") == null ? "" : rs.getString("kd_penyakit").trim().toUpperCase();
                    String nm = rs.getString("nm") == null ? "" : rs.getString("nm").toLowerCase();
                    if (kd.matches("^(S\\d\\d|T0\\d|T1[0-4]|T2\\d|T3[0-2]|T79).*")
                            || nm.contains("luka") || nm.contains("vulnus") || nm.contains("wound")
                            || nm.contains("laserasi") || nm.contains("ekskoriasi") || nm.contains("abrasi") || nm.contains("combustio")) {
                        return "Luka-luka";
                    }
                }
            }
        } catch (Exception ignored) {}
        try (PreparedStatement ps = kon.prepareStatement(
                "select ifnull(keluhan_utama,'') keluhan, ifnull(plan,'') plan from data_triase_igd where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String gab = (rs.getString("keluhan") + " " + rs.getString("plan")).toLowerCase();
                    if (gab.contains("false emergency") || gab.contains("false-emergency")) return "False Emergency";
                    if (gab.contains("luka") || gab.contains("vulnus")) return "Luka-luka";
                }
            }
        } catch (Exception ignored) {}
        return "-";
    }

    /** Potongan JSON serviceType & reasonCode untuk Encounter IGD DOA (Playbook SIRS 2026). */
    public static String buildIgdDoAExtraJson() {
        return "\"serviceType\": {\"coding\": [{\"system\": \"http://terminology.hl7.org/CodeSystem/service-type\",\"code\": \"85\",\"display\": \"Death service information\"}]},\n"
                + "\"reasonCode\": [{\"coding\": [{\"system\": \"http://snomed.info/sct\",\"code\": \"63238001\",\"display\": \"Dead on arrival at hospital\"}],\"text\": \"Pasien datang ke UGD sudah meninggal di perjalanan\"}],\n";
    }

    private static String formatTanggalKontrolIndo(String rawDate) {
        if (rawDate == null) return "";
        String d = rawDate.trim();
        if (d.length() < 10 || d.startsWith("0000-00-00")) return "";
        String ymd = d.substring(0, 10);
        try {
            return LocalDate.parse(ymd).format(DateTimeFormatter.ofPattern("dd MMMM yyyy", new Locale("id", "ID")));
        } catch (Exception e) {
            return ymd;
        }
    }

    private static String buildKontrolText(String tglYmd, String poliAtauKet, String labelSurat, String noSurat) {
        String tglIndo = formatTanggalKontrolIndo(tglYmd);
        if (tglIndo.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("Anjuran dokter untuk pulang dan kontrol kembali tanggal ").append(tglIndo);
        String tujuan = poliAtauKet == null ? "" : poliAtauKet.trim();
        if (!tujuan.isEmpty() && !"-".equals(tujuan)) {
            sb.append(" ke ").append(tujuan);
        }
        String nomor = noSurat == null ? "" : noSurat.trim();
        if (!nomor.isEmpty() && !"-".equals(nomor)) {
            sb.append(" (").append(labelSurat).append(": ").append(nomor).append(")");
        }
        return sb.toString();
    }

    private static boolean isStatusTidakPulangNormal(String sttsReg) {
        if (sttsReg == null) return false;
        String s = sttsReg.trim();
        return "Dirujuk".equalsIgnoreCase(s) || "Batal".equalsIgnoreCase(s)
                || "Pulang Paksa".equalsIgnoreCase(s) || "Meninggal".equalsIgnoreCase(s);
    }

    private static String[] loadKonteksKontrol(Connection kon, String noRawat, String noRm, boolean isRanap) {
        String rm = noRm == null ? "" : noRm.trim();
        String tglReg = "";
        String sttsReg = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select no_rkm_medis, ifnull(tgl_registrasi,'') tgl, ifnull(stts,'') stts from reg_periksa where no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (rm.isEmpty()) rm = rs.getString("no_rkm_medis") == null ? "" : rs.getString("no_rkm_medis").trim();
                    tglReg = rs.getString("tgl").trim();
                    sttsReg = rs.getString("stts").trim();
                }
            }
        } catch (Exception ignored) {}
        if (isStatusTidakPulangNormal(sttsReg)) {
            return null;
        }
        String tglAwal = (tglReg.length() >= 10 && !tglReg.startsWith("0000")) ? tglReg.substring(0, 10) : LocalDate.now().toString();
        String tglAkhir = tglAwal;
        if (isRanap) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select min(tgl_masuk) awal, max(case when tgl_keluar is not null and tgl_keluar<>'0000-00-00' then tgl_keluar else null end) akhir "
                    + "from kamar_inap where no_rawat=?")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String awal = rs.getString("awal");
                        String akhir = rs.getString("akhir");
                        if (awal != null && awal.length() >= 10 && !awal.startsWith("0000") && awal.substring(0, 10).compareTo(tglAwal) < 0) {
                            tglAwal = awal.substring(0, 10);
                        }
                        if (akhir != null && akhir.length() >= 10 && !akhir.startsWith("0000")) {
                            tglAkhir = akhir.substring(0, 10);
                        } else {
                            tglAkhir = LocalDate.now().toString();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        if (tglAkhir.compareTo(tglAwal) < 0) {
            tglAkhir = tglAwal;
        }
        return new String[]{rm, tglAwal, tglAkhir};
    }

    private static String queryKontrolSurat(Connection kon, String sql, String param1, String tglAwal, String tglAkhir, String labelSurat) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, param1);
            if (tglAwal != null) {
                ps.setString(2, tglAwal);
                ps.setString(3, tglAkhir);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return buildKontrolText(rs.getString(1), rs.getString(2), labelSurat, rs.getString(3));
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static final class KontrolDetail {
        public final String tglKontrol;
        public final String poliAtauKet;
        public final String noSurat;
        public final String sumber;
        public final String text;

        KontrolDetail(String tglKontrol, String poliAtauKet, String noSurat, String sumber, String text) {
            this.tglKontrol = tglKontrol;
            this.poliAtauKet = poliAtauKet;
            this.noSurat = noSurat;
            this.sumber = sumber;
            this.text = text;
        }
    }

    private static KontrolDetail queryKontrolDetail(
            Connection kon, String sql, String param1, String tglAwal, String tglAkhir, String labelSurat, String sumber) {
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, param1);
            if (tglAwal != null) {
                ps.setString(2, tglAwal);
                ps.setString(3, tglAkhir);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String tgl = rs.getString(1) == null ? "" : rs.getString(1).trim();
                    String poli = rs.getString(2) == null ? "" : rs.getString(2).trim();
                    String nomor = rs.getString(3) == null ? "" : rs.getString(3).trim();
                    String txt = buildKontrolText(tgl, poli, labelSurat, nomor);
                    if (!txt.isEmpty()) {
                        String ymd = tgl.length() >= 10 ? tgl.substring(0, 10) : tgl;
                        return new KontrolDetail(ymd, poli, nomor, sumber, txt);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Resolusi detail rencana kontrol kembali dari Surat Kontrol BPJS, Resume Ranap, SKDP, Surat Kontrol Umum, atau Booking. */
    public static KontrolDetail resolveRencanaKontrolDetail(Connection kon, String noRawat, String noRm, boolean isRanap) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return null;
        String[] ctx = loadKonteksKontrol(kon, noRawat.trim(), noRm, isRanap);
        if (ctx == null) return null;
        String rm = ctx[0], tglAwal = ctx[1], tglAkhir = ctx[2];

        // 1. Surat Kontrol BPJS VClaim (relasi no_rawat lewat bridging_sep)
        KontrolDetail kd = queryKontrolDetail(kon,
                "select bsk.tgl_rencana, ifnull(bsk.nm_poli_bpjs,''), bsk.no_surat "
                + "from bridging_surat_kontrol_bpjs bsk inner join bridging_sep bs on bs.no_sep=bsk.no_sep "
                + "where bs.no_rawat=? and bsk.tgl_rencana is not null and bsk.tgl_rencana<>'0000-00-00' "
                + "order by bsk.tgl_surat desc, bsk.tgl_rencana desc limit 1",
                noRawat.trim(), null, null, "No. Surat Kontrol", "bridging_surat_kontrol_bpjs");
        if (kd != null) return kd;

        // 2. Resume Medis Ranap (hanya jika dilanjutkan = 'Kembali Ke RS' dan tanggal kontrol >= tglAwal)
        if (isRanap) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select date(kontrol), ifnull(ket_dilanjutkan,'') from resume_pasien_ranap "
                    + "where no_rawat=? and dilanjutkan='Kembali Ke RS' and kontrol is not null "
                    + "and date(kontrol)<>'0000-00-00' and date(kontrol)>=? limit 1")) {
                ps.setString(1, noRawat.trim());
                ps.setString(2, tglAwal);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String tgl = rs.getString(1) == null ? "" : rs.getString(1).trim();
                        String ket = rs.getString(2) == null ? "" : rs.getString(2).trim();
                        String txt = buildKontrolText(tgl, ket, "", "");
                        if (!txt.isEmpty()) {
                            String ymd = tgl.length() >= 10 ? tgl.substring(0, 10) : tgl;
                            return new KontrolDetail(ymd, ket, "", "resume_pasien_ranap", txt);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        if (rm.isEmpty()) return null;

        // 3. SKDP Internal (skdp_bpjs)
        kd = queryKontrolDetail(kon,
                "select date(tanggal_datang), '', no_antrian from skdp_bpjs "
                + "where no_rkm_medis=? and status<>'Batal Periksa' "
                + "and date(tanggal_rujukan) between ? and ? and date(tanggal_datang)>date(tanggal_rujukan) "
                + "order by tanggal_rujukan desc, no_antrian desc limit 1",
                rm, tglAwal, tglAkhir, "No. SKDP", "skdp_bpjs");
        if (kd != null) return kd;

        // 4. Surat Kontrol Umum (surat_kontrol_umum)
        kd = queryKontrolDetail(kon,
                "select date(tanggal_datang), '', no_surat from surat_kontrol_umum "
                + "where no_rkm_medis=? and status<>'Batal Periksa' "
                + "and date(tanggal_rujukan) between ? and ? and date(tanggal_datang)>date(tanggal_rujukan) "
                + "order by tanggal_rujukan desc, no_antrian desc limit 1",
                rm, tglAwal, tglAkhir, "No. Surat Kontrol", "surat_kontrol_umum");
        if (kd != null) return kd;

        // 5. Fallback: Booking Registrasi kontrol berikutnya
        return queryKontrolDetail(kon,
                "select br.tanggal_periksa, ifnull(pl.nm_poli,''), '' from booking_registrasi br "
                + "left join poliklinik pl on pl.kd_poli=br.kd_poli "
                + "where br.no_rkm_medis=? and br.status<>'Batal' "
                + "and br.tanggal_booking between ? and ? and br.tanggal_periksa>br.tanggal_booking "
                + "order by br.tanggal_periksa asc limit 1",
                rm, tglAwal, tglAkhir, "", "booking_registrasi");
    }

    /** Resolusi teks anjuran pulang + rencana kontrol kembali dari Surat Kontrol BPJS, Resume Ranap, SKDP, Surat Kontrol Umum, atau Booking. */
    public static String resolveRencanaKontrolText(Connection kon, String noRawat, String noRm, boolean isRanap) {
        KontrolDetail kd = resolveRencanaKontrolDetail(kon, noRawat, noRm, isRanap);
        return kd != null ? kd.text : "";
    }

    /** Kirim ServiceRequest Rencana Kontrol Kembali (satu_sehat_servicerequest_kontrol). Idempoten. */
    public static int kirimServiceRequestKontrol(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }
        String orgId;
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { orgId = ""; }

        String[] ctx = resolveCtx(kon, api, cek, noRawat, log);
        if (ctx == null) return 0;
        String idEnc = ctx[0], nama = ctx[2], status = ctx[3], tglIso = ctx[4], idP = ctx[5];

        try (PreparedStatement ps = kon.prepareStatement(
                "select id_servicerequest from satu_sehat_servicerequest_kontrol where no_rawat=? and ifnull(id_servicerequest,'')<>'' limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (log != null) log.append("&nbsp;&nbsp;<i>ServiceRequest Kontrol sudah terkirim.</i><br>");
                    return 0;
                }
            }
        } catch (Exception ignored) {}

        boolean isRanap = "Ranap".equalsIgnoreCase(status);
        String noRm = "", ktpDok = "", nmDok = "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select rp.no_rkm_medis, ifnull(pg.no_ktp,'') ktpdok, ifnull(pg.nama,'') nmdok "
                + "from reg_periksa rp left join pegawai pg on pg.nik=rp.kd_dokter where rp.no_rawat=? limit 1")) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    noRm = rs.getString("no_rkm_medis");
                    ktpDok = rs.getString("ktpdok");
                    nmDok = rs.getString("nmdok");
                }
            }
        } catch (Exception ignored) {}
        if (isRanap) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select ifnull(pg.no_ktp,'') ktpdok, ifnull(pg.nama,'') nmdok from dpjp_ranap dr "
                    + "inner join pegawai pg on pg.nik=dr.kd_dokter where dr.no_rawat=? limit 1")) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && !rs.getString("ktpdok").trim().isEmpty()) {
                        ktpDok = rs.getString("ktpdok");
                        nmDok = rs.getString("nmdok");
                    }
                }
            } catch (Exception ignored) {}
        }

        KontrolDetail kd = resolveRencanaKontrolDetail(kon, noRawat, noRm, isRanap);
        if (kd == null) {
            if (log != null) log.append("&nbsp;&nbsp;<i>Tidak ada rencana kontrol kembali.</i><br>");
            return 0;
        }

        String idDok = (ktpDok == null || ktpDok.trim().isEmpty()) ? "" : cek.tampilIDParktisi(ktpDok.trim());
        if (idDok == null) idDok = "";
        String authoredUtc = fungsi.IsoTime.toUtc(tglIso);
        String occUtc = fungsi.IsoTime.toUtc(kd.tglKontrol + "T08:00:00+07:00");

        String requesterJson = idDok.isEmpty() ? "" :
                "\"requester\":{\"reference\":\"Practitioner/" + idDok + "\",\"display\":\"" + esc(nmDok) + "\"},";
        String identJson = kd.noSurat.isEmpty() ? "" :
                "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\",\"value\":\"" + esc(kd.noSurat) + "\"}],";

        String json = "{\"resourceType\":\"ServiceRequest\","
                + identJson
                + "\"status\":\"active\",\"intent\":\"order\","
                + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"386053000\",\"display\":\"Evaluation procedure (procedure)\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"185389009\",\"display\":\"Follow-up visit\"}],\"text\":\"" + esc(kd.text) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                + (authoredUtc.isEmpty() ? "" : "\"authoredOn\":\"" + authoredUtc + "\",")
                + requesterJson
                + "\"performer\":[{\"reference\":\"Organization/" + orgId + "\"}],"
                + (occUtc.isEmpty() ? "" : "\"occurrenceDateTime\":\"" + occUtc + "\",")
                + "\"patientInstruction\":\"" + esc(kd.text) + "\"}";

        String idSr = post(api, link, "ServiceRequest", json, log);
        if (!idSr.isEmpty()) {
            try (PreparedStatement w = kon.prepareStatement(
                    "replace into satu_sehat_servicerequest_kontrol (no_rawat,no_surat,sumber,tgl_kontrol,id_servicerequest,tgl_kirim) values (?,?,?,?,?,now())")) {
                w.setString(1, noRawat);
                w.setString(2, kd.noSurat);
                w.setString(3, kd.sumber);
                w.setString(4, kd.tglKontrol);
                w.setString(5, idSr);
                w.executeUpdate();
            } catch (Exception ignored) {}
            if (log != null) log.append("&nbsp;&nbsp;<font color='green'>✓ ServiceRequest Kontrol (" + esc(kd.tglKontrol) + ")</font><br>");
            return 1;
        }
        return 0;
    }

    /** Potongan JSON Encounter.length dalam menit berdasarkan period.start dan period.end yang sudah ada. */
    public static String buildEncounterLengthJson(String startIso, String endIso) {
        if (startIso == null || endIso == null || startIso.trim().isEmpty() || endIso.trim().isEmpty()) {
            return "";
        }
        try {
            OffsetDateTime s = OffsetDateTime.parse(startIso.trim());
            OffsetDateTime e = OffsetDateTime.parse(endIso.trim());
            long mins = ChronoUnit.MINUTES.between(s, e);
            if (mins < 1) mins = 1;
            return ",\"length\":{\"value\":" + mins + ",\"unit\":\"min\",\"system\":\"http://unitsofmeasure.org\",\"code\":\"min\"}";
        } catch (Exception ignored) {
            return "";
        }
    }

    /** Potongan JSON Encounter.extension: EncounterToFacility, EncounterToSpecialty, EncounterToEpisode, dan HealthcareService (jika termapping). */
    public static String buildEncounterExtensionsJson(
            Connection kon, String noRawat, String kdPoli, String episodeId, String encounterToEpisodeHint) {
        String sttsDaftar = "";
        String statusPoli = "";
        String noRm = "";
        String tglReg = "";
        if (kon != null && noRawat != null && !noRawat.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select ifnull(stts_daftar,'') stts_daftar, ifnull(status_poli,'') status_poli, "
                    + "ifnull(no_rkm_medis,'') no_rkm_medis, ifnull(tgl_registrasi,'') tgl_registrasi "
                    + "from reg_periksa where no_rawat=? limit 1")) {
                ps.setString(1, noRawat.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        sttsDaftar = rs.getString("stts_daftar").trim();
                        statusPoli = rs.getString("status_poli").trim();
                        noRm = rs.getString("no_rkm_medis").trim();
                        tglReg = rs.getString("tgl_registrasi").trim();
                    }
                }
            } catch (Exception ignored) {}
        }

        String toFacility = "Lama".equalsIgnoreCase(sttsDaftar) ? "returning" : "new";
        String toSpecialty = "Lama".equalsIgnoreCase(statusPoli) ? "returning" : "new";
        String toEpisode = resolveEncounterToEpisode(kon, noRawat, noRm, tglReg, episodeId, encounterToEpisodeHint);

        String idHs = "";
        if (kon != null && kdPoli != null && !kdPoli.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select ifnull(id_healthcareservice,'') from satu_sehat_mapping_healthcareservice where kd_poli=? limit 1")) {
                ps.setString(1, kdPoli.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idHs = rs.getString(1) == null ? "" : rs.getString(1).trim();
                }
            } catch (Exception ignored) {}
        }

        return ",\"extension\":["
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToFacility\",\"valueCode\":\"" + toFacility + "\"},"
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToSpecialty\",\"valueCode\":\"" + toSpecialty + "\"},"
                + "{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/EncounterToEpisode\",\"valueCode\":\"" + toEpisode + "\"}"
                + (idHs.isEmpty() ? "" : ",{\"url\":\"https://fhir.kemkes.go.id/r4/StructureDefinition/HealthcareService\",\"valueReference\":{\"reference\":\"HealthcareService/" + esc(idHs) + "\"}}")
                + "]";
    }

    private static String resolveEncounterToEpisode(
            Connection kon, String noRawat, String noRm, String tglReg, String episodeId, String hint) {
        if (hint != null && ("new".equalsIgnoreCase(hint.trim()) || "returning".equalsIgnoreCase(hint.trim()))) {
            return hint.trim().toLowerCase();
        }
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "new";
        String nr = noRawat.trim();

        // 1. Cek diagnosa_pasien.status_penyakit ('Lama' -> returning, 'Baru' -> new)
        try (PreparedStatement ps = kon.prepareStatement(
                "select status_penyakit from diagnosa_pasien where no_rawat=? and status_penyakit is not null order by prioritas asc limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String sp = rs.getString(1);
                    if ("Lama".equalsIgnoreCase(sp)) return "returning";
                    if ("Baru".equalsIgnoreCase(sp)) return "new";
                }
            }
        } catch (Exception ignored) {}

        // 2. Cek bridging_sep (tujuankunjungan='2' atau noskdp terisi)
        try (PreparedStatement ps = kon.prepareStatement(
                "select tujuankunjungan, ifnull(noskdp,'') noskdp from bridging_sep where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if ("2".equals(rs.getString("tujuankunjungan")) || !rs.getString("noskdp").trim().isEmpty()) {
                        return "returning";
                    }
                }
            }
        } catch (Exception ignored) {}

        // 3. Cek referensi_mobilejkn_bpjs (jeniskunjungan '3 (Kontrol)')
        try (PreparedStatement ps = kon.prepareStatement(
                "select jeniskunjungan from referensi_mobilejkn_bpjs where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString(1) != null && rs.getString(1).startsWith("3")) {
                    return "returning";
                }
            }
        } catch (Exception ignored) {}

        // 4. Cek SKDP / Surat Kontrol Umum yang tanggal_datang-nya bertepatan dengan tgl_registrasi kunjungan ini
        if (noRm != null && !noRm.isEmpty() && tglReg != null && tglReg.length() >= 10) {
            String ymd = tglReg.substring(0, 10);
            try (PreparedStatement ps = kon.prepareStatement(
                    "select 1 from skdp_bpjs where no_rkm_medis=? and date(tanggal_datang)=? and status<>'Batal Periksa' limit 1")) {
                ps.setString(1, noRm);
                ps.setString(2, ymd);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return "returning";
                }
            } catch (Exception ignored) {}
            try (PreparedStatement ps = kon.prepareStatement(
                    "select 1 from surat_kontrol_umum where no_rkm_medis=? and date(tanggal_datang)=? and status<>'Batal Periksa' limit 1")) {
                ps.setString(1, noRm);
                ps.setString(2, ymd);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return "returning";
                }
            } catch (Exception ignored) {}
        }

        // 5. Cek apakah EpisodeOfCare sudah punya kunjungan sebelumnya
        if (episodeId != null && !episodeId.trim().isEmpty()) {
            try (PreparedStatement ps = kon.prepareStatement(
                    "select count(distinct no_rawat) from satu_sehat_episodeofcare where id_episodeofcare=? and no_rawat<>?")) {
                ps.setString(1, episodeId.trim());
                ps.setString(2, nr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) return "returning";
                }
            } catch (Exception ignored) {}
        }
        return "new";
    }

    /** Ambil teks keluhan utama dari pemeriksaan_ralan, pemeriksaan_ranap, resume_pasien, resume_pasien_ranap, atau data_triase_igd. */
    public static String resolveChiefComplaintText(Connection kon, String noRawat) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "";
        String nr = noRawat.trim();
        String[] queries = {
            "select keluhan from pemeriksaan_ralan where no_rawat=? and ifnull(keluhan,'')<>'' order by tgl_perawatan desc, jam_rawat desc limit 1",
            "select keluhan from pemeriksaan_ranap where no_rawat=? and ifnull(keluhan,'')<>'' order by tgl_perawatan desc, jam_rawat desc limit 1",
            "select keluhan_utama from resume_pasien where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1",
            "select keluhan_utama from resume_pasien_ranap where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1",
            "select keluhan_utama from data_triase_igd where no_rawat=? and ifnull(keluhan_utama,'')<>'' limit 1"
        };
        for (String sql : queries) {
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, nr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String val = rs.getString(1);
                        if (val != null && !val.trim().isEmpty() && !"-".equals(val.trim())) {
                            return val.replace('\r', ' ').replace('\n', ' ').trim();
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return "";
    }

    /** Pastikan Condition Keluhan Utama (problem-list-item) sudah dikirim ke SATUSEHAT dan tercatat di satu_sehat_condition_keluhan. */
    public static String ensureChiefComplaintCondition(
            Connection kon, ApiSatuSehat api, String link, String noRawat,
            String idEncounter, String idPasien, String nmPasien) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "";
        String nr = noRawat.trim();
        try (PreparedStatement ps = kon.prepareStatement(
                "select ifnull(id_condition,'') from satu_sehat_condition_keluhan where no_rawat=? limit 1")) {
            ps.setString(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && !rs.getString(1).trim().isEmpty()) {
                    return rs.getString(1).trim();
                }
            }
        } catch (Exception ignored) {}

        String keluhan = resolveChiefComplaintText(kon, nr);
        if (keluhan.isEmpty() || api == null || link == null || link.isEmpty()
                || idEncounter == null || idEncounter.isEmpty() || idPasien == null || idPasien.isEmpty()) {
            return "";
        }

        String json = "{\"resourceType\":\"Condition\","
                + "\"clinicalStatus\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-clinical\",\"code\":\"active\",\"display\":\"Active\"}]},"
                + "\"category\":[{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/condition-category\",\"code\":\"problem-list-item\",\"display\":\"Problem List Item\"}]}],"
                + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"404684003\",\"display\":\"Clinical finding\"}],\"text\":\"" + esc(keluhan) + "\"},"
                + "\"subject\":{\"reference\":\"Patient/" + idPasien + "\",\"display\":\"" + esc(nmPasien) + "\"},"
                + "\"encounter\":{\"reference\":\"Encounter/" + idEncounter + "\"}}";
        String idCond = post(api, link, "Condition", json, null);
        if (!idCond.isEmpty()) {
            try (PreparedStatement w = kon.prepareStatement(
                    "replace into satu_sehat_condition_keluhan (no_rawat,keluhan,id_condition,tgl_kirim) values (?,?,?,now())")) {
                w.setString(1, nr);
                w.setString(2, keluhan);
                w.setString(3, idCond);
                w.executeUpdate();
            } catch (Exception ignored) {}
        }
        return idCond;
    }

    /** Potongan JSON elemen Encounter.diagnosis untuk Chief Complaint (CC) jika satu_sehat_condition_keluhan sudah ada. */
    public static String buildChiefComplaintDiagnosisJson(Connection kon, String noRawat) {
        if (kon == null || noRawat == null || noRawat.trim().isEmpty()) return "";
        try (PreparedStatement ps = kon.prepareStatement(
                "select ifnull(id_condition,'') id_cond, ifnull(keluhan,'') keluhan from satu_sehat_condition_keluhan where no_rawat=? limit 1")) {
            ps.setString(1, noRawat.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String idCond = rs.getString("id_cond").trim();
                    String kel = rs.getString("keluhan").replace('\r', ' ').replace('\n', ' ').trim();
                    if (!idCond.isEmpty()) {
                        return "{\"condition\":{\"reference\":\"Condition/" + esc(idCond) + "\""
                                + (kel.isEmpty() ? "" : ",\"display\":\"" + esc(kel) + "\"")
                                + "},\"use\":{\"coding\":[{\"system\":\"http://terminology.hl7.org/CodeSystem/diagnosis-role\",\"code\":\"CC\",\"display\":\"Chief Complaint\"}]}}";
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    /** Potongan JSON hospitalization.dischargeDisposition sesuai Playbook SATUSEHAT - SIRS 2026 (Tabel 32). */
    public static String buildDischargeDispositionJson(
            String outcomeIgd, boolean isIgd, boolean isRanap,
            boolean meninggal, boolean kurang48Jam, String sttsPulangRanap) {
        return buildDischargeDispositionJson(null, "", "", outcomeIgd, isIgd, isRanap, meninggal, kurang48Jam, sttsPulangRanap);
    }

    /** Potongan JSON hospitalization.dischargeDisposition termasuk anjuran pulang + rencana kontrol (Ralan & Ranap). */
    public static String buildDischargeDispositionJson(
            Connection kon, String noRawat, String noRm,
            String outcomeIgd, boolean isIgd, boolean isRanap,
            boolean meninggal, boolean kurang48Jam, String sttsPulangRanap) {
        String system = "http://terminology.hl7.org/CodeSystem/discharge-disposition";
        String code = "";
        String display = "";

        if (meninggal) {
            system = "http://terminology.kemkes.go.id/CodeSystem/discharge-disposition";
            code = kurang48Jam ? "exp-lt48h" : "exp-gt48h";
            display = kurang48Jam ? "Meninggal <48 jam" : "Meninggal >48 jam";
        } else if (isIgd && outcomeIgd != null && !outcomeIgd.trim().isEmpty() && !"-".equals(outcomeIgd.trim())) {
            String out = outcomeIgd.trim();
            if ("Luka-luka".equalsIgnoreCase(out)) {
                system = "http://snomed.info/sct";
                code = "416462003";
                display = "Wound";
            } else if ("False Emergency".equalsIgnoreCase(out)) {
                system = "http://terminology.kemkes.go.id/";
                code = "TK000323";
                display = "False emergency";
            } else if ("Dirujuk".equalsIgnoreCase(out)) {
                code = "other-hcf";
                display = "Other healthcare facility";
            } else if ("Pulang Paksa".equalsIgnoreCase(out)) {
                code = "aadvice";
                display = "Left against advice";
            } else if ("Lain-lain".equalsIgnoreCase(out)) {
                code = "oth";
                display = "Other";
            }
        } else if (isRanap) {
            if (SatuSehatEpisodeOfCareHelper.isStatusPulangSembuh(sttsPulangRanap)) {
                code = "home";
                display = "Home";
            } else if ("Rujuk".equalsIgnoreCase(sttsPulangRanap)) {
                code = "other-hcf";
                display = "Other healthcare facility";
            } else if (SatuSehatEpisodeOfCareHelper.isStatusPulangBatal(sttsPulangRanap)) {
                code = "aadvice";
                display = "Left against advice";
            }
        }

        String rencanaKontrolText = "";
        if (!meninggal && (code.isEmpty() || "home".equals(code)) && kon != null && noRawat != null && !noRawat.trim().isEmpty()) {
            boolean bolehCekKontrol = !isRanap
                    || "home".equals(code)
                    || (!"Rujuk".equalsIgnoreCase(sttsPulangRanap) && !SatuSehatEpisodeOfCareHelper.isStatusPulangBatal(sttsPulangRanap));
            if (bolehCekKontrol) {
                rencanaKontrolText = resolveRencanaKontrolText(kon, noRawat, noRm, isRanap);
                if (code.isEmpty() && !rencanaKontrolText.isEmpty()) {
                    code = "home";
                    display = "Home";
                }
            }
        }

        if (code.isEmpty()) return "";
        String textField = ("home".equals(code) && !rencanaKontrolText.isEmpty())
                ? ",\"text\": \"" + esc(rencanaKontrolText.replace('\r', ' ').replace('\n', ' ').trim()) + "\""
                : "";
        return ",\"hospitalization\": {\"dischargeDisposition\": {\"coding\": [{"
                + "\"system\": \"" + system + "\","
                + "\"code\": \"" + code + "\","
                + "\"display\": \"" + display + "\""
                + "}]" + textField + "}}";
    }

    /** Kirim ServiceRequest Konsultasi Internal Antar-Dokter dari tabel konsultasi_medik. Idempoten via satu_sehat_servicerequest_konsultasi. */
    public static int kirimServiceRequestKonsultasi(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }
        String orgId;
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { orgId = ""; }

        String[] ctx = resolveCtx(kon, api, cek, noRawat, log);
        if (ctx == null) return 0;
        String idEnc = ctx[0], nama = ctx[2], idP = ctx[5];

        int sent = 0;
        String sql = "select km.no_permintaan, km.tanggal, ifnull(km.jenis_permintaan,'Konsultasi') jenis, "
                + "ifnull(km.kd_dokter,'') kd_req, ifnull(pg1.no_ktp,'') ktp_req, ifnull(pg1.nama,'') nm_req, "
                + "ifnull(km.kd_dokter_dikonsuli,'') kd_perf, ifnull(pg2.no_ktp,'') ktp_perf, ifnull(pg2.nama,'') nm_perf, "
                + "ifnull(km.diagnosa_kerja,'') diag, ifnull(km.uraian_konsultasi,'') uraian "
                + "from konsultasi_medik km "
                + "left join pegawai pg1 on pg1.nik=km.kd_dokter "
                + "left join pegawai pg2 on pg2.nik=km.kd_dokter_dikonsuli "
                + "left join satu_sehat_servicerequest_konsultasi sk on sk.no_permintaan=km.no_permintaan "
                + "where km.no_rawat=? and ifnull(sk.id_servicerequest,'')=''";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noPerm = rs.getString("no_permintaan");
                    String jenis = rs.getString("jenis");
                    String tglStr = rs.getString("tanggal") == null ? "" : rs.getString("tanggal").trim();
                    String authoredUtc = tglStr.length() >= 19
                            ? fungsi.IsoTime.toUtc(tglStr.substring(0, 10) + "T" + tglStr.substring(11, 19) + "+07:00")
                            : "";
                    String ktpReq = rs.getString("ktp_req").trim();
                    String ktpPerf = rs.getString("ktp_perf").trim();
                    String idReq = ktpReq.isEmpty() ? "" : cek.tampilIDParktisi(ktpReq);
                    String idPerf = ktpPerf.isEmpty() ? "" : cek.tampilIDParktisi(ktpPerf);
                    String diag = rs.getString("diag").replace('\r', ' ').replace('\n', ' ').trim();
                    String uraian = rs.getString("uraian").replace('\r', ' ').replace('\n', ' ').trim();

                    String reqJson = (idReq == null || idReq.isEmpty()) ? ""
                            : "\"requester\":{\"reference\":\"Practitioner/" + idReq + "\",\"display\":\"" + esc(rs.getString("nm_req")) + "\"},";
                    String perfRef = (idPerf != null && !idPerf.isEmpty())
                            ? "{\"reference\":\"Practitioner/" + idPerf + "\",\"display\":\"" + esc(rs.getString("nm_perf")) + "\"}"
                            : "{\"reference\":\"Organization/" + orgId + "\"}";
                    String reasonJson = diag.isEmpty() || "-".equals(diag) ? ""
                            : ",\"reasonCode\":[{\"text\":\"" + esc(diag) + "\"}]";
                    String noteJson = uraian.isEmpty() || "-".equals(uraian) ? ""
                            : ",\"note\":[{\"text\":\"" + esc(uraian) + "\"}]";

                    String json = "{\"resourceType\":\"ServiceRequest\","
                            + "\"identifier\":[{\"system\":\"http://sys-ids.kemkes.go.id/servicerequest/" + orgId + "\",\"value\":\"" + esc(noPerm) + "\"}],"
                            + "\"status\":\"active\",\"intent\":\"order\","
                            + "\"category\":[{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"11429006\",\"display\":\"Consultation\"}]}],"
                            + "\"code\":{\"coding\":[{\"system\":\"http://snomed.info/sct\",\"code\":\"11429006\",\"display\":\"Consultation\"}],\"text\":\"" + esc(jenis) + "\"},"
                            + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + (authoredUtc.isEmpty() ? "" : "\"authoredOn\":\"" + authoredUtc + "\",")
                            + reqJson
                            + "\"performer\":[" + perfRef + "]"
                            + reasonJson + noteJson + "}";

                    String idSr = post(api, link, "ServiceRequest", json, log);
                    if (!idSr.isEmpty()) {
                        try (PreparedStatement w = kon.prepareStatement(
                                "replace into satu_sehat_servicerequest_konsultasi (no_permintaan,no_rawat,jenis_permintaan,id_servicerequest,tgl_kirim) values (?,?,?,?,now())")) {
                            w.setString(1, noPerm);
                            w.setString(2, noRawat);
                            w.setString(3, jenis);
                            w.setString(4, idSr);
                            w.executeUpdate();
                        } catch (Exception ignored) {}
                        sent++;
                        if (log != null) log.append("&nbsp;&nbsp;<font color='green'>✓ ServiceRequest Konsultasi " + esc(noPerm) + "</font><br>");
                    }
                }
            }
        } catch (Exception ignored) {}
        if (sent == 0 && log != null) log.append("&nbsp;&nbsp;<i>Tidak ada Konsultasi Internal baru.</i><br>");
        return sent;
    }

    private static int kirimSatuAwalRanap(
            Connection kon, ApiSatuSehat api, SatuSehatCekNIK cek, String link, String orgId,
            String noRawat, String idEnc, String idP, String nama,
            String jenisPengkajian, String loincCode, String loincDisp, String title,
            String[] candidateSqls, StringBuilder log) {
        try (PreparedStatement ck = kon.prepareStatement(
                "select id_composition from satu_sehat_composition_awal_ranap where no_rawat=? and jenis_pengkajian=? and ifnull(id_composition,'')<>'' limit 1")) {
            ck.setString(1, noRawat);
            ck.setString(2, jenisPengkajian);
            try (ResultSet rck = ck.executeQuery()) {
                if (rck.next()) return 0;
            }
        } catch (Exception ignored) {}

        for (String sql : candidateSqls) {
            try (PreparedStatement ps = kon.prepareStatement(sql)) {
                ps.setString(1, noRawat);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String tgl = rs.getString("tgl") == null ? "" : rs.getString("tgl").trim();
                        String ktp = rs.getString("ktp") == null ? "" : rs.getString("ktp").trim();
                        String nmPetugas = rs.getString("nm_petugas") == null ? "" : rs.getString("nm_petugas").trim();
                        String narasi = rs.getString("narasi") == null ? "" : rs.getString("narasi").replace('\r', ' ').replace('\n', ' ').trim();
                        if (narasi.isEmpty()) narasi = title + " pasien " + nama;
                        String idPrak = ktp.isEmpty() ? "" : cek.tampilIDParktisi(ktp);
                        if (idPrak == null || idPrak.isEmpty()) continue;

                        String dateUtc = tgl.length() >= 19
                                ? fungsi.IsoTime.toUtc(tgl.substring(0, 10) + "T" + tgl.substring(11, 19) + "+07:00")
                                : fungsi.IsoTime.toUtc(LocalDate.now().toString() + "T08:00:00+07:00");
                        String json = "{\"resourceType\":\"Composition\","
                                + "\"identifier\":{\"system\":\"http://sys-ids.kemkes.go.id/composition/" + orgId + "\",\"value\":\"" + esc(noRawat + "-" + jenisPengkajian) + "\"},"
                                + "\"status\":\"final\","
                                + "\"type\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + loincDisp + "\"}]},"
                                + "\"category\":[{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"LP173421-1\",\"display\":\"Report\"}]}],"
                                + "\"subject\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                                + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                                + "\"date\":\"" + dateUtc + "\","
                                + "\"author\":[{\"reference\":\"Practitioner/" + idPrak + "\",\"display\":\"" + esc(nmPetugas) + "\"}],"
                                + "\"title\":\"" + esc(title) + "\","
                                + "\"custodian\":{\"reference\":\"Organization/" + orgId + "\"},"
                                + "\"section\":[{\"title\":\"" + esc(title) + "\",\"code\":{\"coding\":[{\"system\":\"http://loinc.org\",\"code\":\"" + loincCode + "\",\"display\":\"" + loincDisp + "\"}]},"
                                + "\"text\":{\"status\":\"additional\",\"div\":\"<div xmlns=\\\"http://www.w3.org/1999/xhtml\\\">" + esc(narasi.replace("<", "&lt;").replace(">", "&gt;")) + "</div>\"}}]}";

                        String idComp = post(api, link, "Composition", json, log);
                        if (!idComp.isEmpty()) {
                            try (PreparedStatement w = kon.prepareStatement(
                                    "replace into satu_sehat_composition_awal_ranap (no_rawat,jenis_pengkajian,id_composition,tgl_kirim) values (?,?,?,now())")) {
                                w.setString(1, noRawat);
                                w.setString(2, jenisPengkajian);
                                w.setString(3, idComp);
                                w.executeUpdate();
                            } catch (Exception ignored) {}
                            if (log != null) log.append("&nbsp;&nbsp;<font color='green'>✓ " + esc(title) + "</font><br>");
                            return 1;
                        }
                        return 0;
                    }
                }
            } catch (Exception ignored) {}
        }
        return 0;
    }

    /** Kirim Composition Pengkajian Awal Medis & Keperawatan Rawat Inap (bila ada). Idempoten via satu_sehat_composition_awal_ranap. */
    public static int kirimPengkajianAwalRanap(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }
        String orgId;
        try { orgId = koneksiDB.IDSATUSEHAT(); } catch (Exception e) { orgId = ""; }

        String[] ctx = resolveCtx(kon, api, cek, noRawat, log);
        if (ctx == null) return 0;
        String idEnc = ctx[0], nama = ctx[2], status = ctx[3], idP = ctx[5];
        if (!"Ranap".equalsIgnoreCase(status)) return 0;

        int sent = 0;
        String[] medisSqls = {
            "select m.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('Keluhan Utama: ',m.keluhan_utama,' | RPS: ',m.rps,' | Diagnosis: ',m.diagnosis,' | Tata Laksana: ',m.tata) narasi "
            + "from penilaian_medis_ranap m left join pegawai pg on pg.nik=m.kd_dokter where m.no_rawat=? limit 1",
            "select m.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('Keluhan Utama: ',m.keluhan_utama,' | RPS: ',m.rps,' | Diagnosis: ',m.diagnosis,' | Tata Laksana: ',m.tata) narasi "
            + "from penilaian_medis_ranap_kandungan m left join pegawai pg on pg.nik=m.kd_dokter where m.no_rawat=? limit 1",
            "select m.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('Pengkajian Awal Medis Neonatus — Diagnosis: ',ifnull(m.diagnosis,''),' | Tata Laksana: ',ifnull(m.tata,'')) narasi "
            + "from penilaian_medis_ranap_neonatus m left join pegawai pg on pg.nik=m.kd_dokter where m.no_rawat=? limit 1"
        };
        sent += kirimSatuAwalRanap(kon, api, cek, link, orgId, noRawat, idEnc, idP, nama,
                "MEDIS", "47039-3", "Inpatient Admission history and physical note",
                "Pengkajian Awal Medis Rawat Inap", medisSqls, log);

        String[] kepSqls = {
            "select k.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('RPS: ',k.rps,' | RPD: ',k.rpd,' | Cara Masuk: ',k.cara_masuk,' | Keadaan: ',k.pemeriksaan_keadaan_umum) narasi "
            + "from penilaian_awal_keperawatan_ranap k left join pegawai pg on pg.nik=k.nip1 where k.no_rawat=? limit 1",
            "select k.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('Keluhan: ',k.keluhan,' | Cara Masuk: ',k.cara_masuk,' | Keadaan: ',k.pemeriksaan_kebidanan_keadaan_umum) narasi "
            + "from penilaian_awal_keperawatan_kebidanan_ranap k left join pegawai pg on pg.nik=k.nip1 where k.no_rawat=? limit 1",
            "select k.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('RPS: ',k.rps,' | RPD: ',k.rpd) narasi "
            + "from penilaian_awal_keperawatan_ranap_bayi k left join pegawai pg on pg.nik=k.nip1 where k.no_rawat=? limit 1",
            "select k.tanggal tgl, ifnull(pg.no_ktp,'') ktp, ifnull(pg.nama,'') nm_petugas, "
            + "concat('Keluhan Utama: ',ifnull(k.keluhan_utama,'')) narasi "
            + "from penilaian_awal_keperawatan_ranap_neonatus k left join pegawai pg on pg.nik=k.nip1 where k.no_rawat=? limit 1"
        };
        sent += kirimSatuAwalRanap(kon, api, cek, link, orgId, noRawat, idEnc, idP, nama,
                "KEPERAWATAN", "34746-8", "Nurse Note",
                "Pengkajian Awal Keperawatan Rawat Inap", kepSqls, log);

        if (sent == 0 && log != null) log.append("&nbsp;&nbsp;<i>Tidak ada Pengkajian Awal Ranap baru.</i><br>");
        return sent;
    }

    /** Kirim NutritionOrder (Order Diet Ranap) yang belum terkirim untuk no_rawat. Idempoten via satu_sehat_nutrition_order. */
    public static int kirimNutritionOrderRanap(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }

        String[] ctx = resolveCtx(kon, api, cek, noRawat, log);
        if (ctx == null) return 0;
        String idEnc = ctx[0], nama = ctx[2], status = ctx[3], idP = ctx[5];
        if (!"Ranap".equalsIgnoreCase(status)) return 0;

        int sent = 0;
        String sql = "select dbd.tanggal, "
                + "ifnull((select group_concat(distinct diet.nama_diet separator ', ') from detail_beri_diet d2 "
                + "inner join diet on diet.kd_diet=d2.kd_diet where d2.no_rawat=dbd.no_rawat and d2.tanggal=dbd.tanggal),'Diet Ranap') as jenis_diet, "
                + "ifnull(pg.no_ktp,'') ktp_dok, ifnull(pg.nama,'') nm_dok "
                + "from (select distinct no_rawat, tanggal from detail_beri_diet where no_rawat=?) dbd "
                + "left join (select no_rawat, max(kd_dokter) kd_dokter from dpjp_ranap group by no_rawat) dr on dr.no_rawat=dbd.no_rawat "
                + "left join pegawai pg on pg.nik=dr.kd_dokter "
                + "left join satu_sehat_nutrition_order sno on sno.no_rawat=dbd.no_rawat and sno.tanggal=dbd.tanggal "
                + "where ifnull(sno.id_nutrition_order,'')=''";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String tgl = rs.getString("tanggal");
                    String tglKey = (tgl != null && tgl.length() >= 10) ? tgl.substring(0, 10) : "";
                    if (tglKey.isEmpty()) continue;
                    String ktpDok = rs.getString("ktp_dok").trim();
                    String idDok = ktpDok.isEmpty() ? "" : cek.tampilIDParktisi(ktpDok);
                    String orderer = (idDok == null || idDok.isEmpty()) ? ""
                            : ",\"orderer\":{\"reference\":\"Practitioner/" + idDok + "\",\"display\":\"" + esc(rs.getString("nm_dok")) + "\"}";
                    String oralDiet = SatuSehatKirimNutritionOrder.buildOralDietBlock(kon, noRawat, tglKey, rs.getString("jenis_diet"));
                    String json = "{\"resourceType\":\"NutritionOrder\",\"status\":\"active\",\"intent\":\"order\","
                            + "\"patient\":{\"reference\":\"Patient/" + idP + "\",\"display\":\"" + esc(nama) + "\"},"
                            + "\"encounter\":{\"reference\":\"Encounter/" + idEnc + "\"},"
                            + "\"dateTime\":\"" + tglKey + "T00:00:00+07:00\"" + orderer + "," + oralDiet + "}";
                    String idNo = post(api, link, "NutritionOrder", json, log);
                    if (!idNo.isEmpty()) {
                        try (PreparedStatement w = kon.prepareStatement(
                                "replace into satu_sehat_nutrition_order (no_rawat,tanggal,id_nutrition_order) values (?,?,?)")) {
                            w.setString(1, noRawat);
                            w.setString(2, tglKey);
                            w.setString(3, idNo);
                            w.executeUpdate();
                        } catch (Exception ignored) {}
                        sent++;
                        if (log != null) log.append("&nbsp;&nbsp;<font color='green'>✓ NutritionOrder " + esc(tglKey) + "</font><br>");
                    }
                }
            }
        } catch (Exception ignored) {}
        if (sent == 0 && log != null) log.append("&nbsp;&nbsp;<i>Tidak ada NutritionOrder baru.</i><br>");
        return sent;
    }

    /** Kirim MedicationAdministration (Pemberian Obat Ranap) yang belum terkirim untuk no_rawat. Idempoten via satu_sehat_medicationadministration. */
    public static int kirimMedicationAdministrationRanap(String noRawat, StringBuilder log) {
        Connection kon = koneksiDB.condb();
        ApiSatuSehat api = new ApiSatuSehat();
        SatuSehatCekNIK cek = new SatuSehatCekNIK();
        String link;
        try { link = koneksiDB.URLFHIRSATUSEHAT(); } catch (Exception e) { link = ""; }

        String[] ctx = resolveCtx(kon, api, cek, noRawat, log);
        if (ctx == null) return 0;
        String idEnc = ctx[0], nama = ctx[2], status = ctx[3], idP = ctx[5];
        if (!"Ranap".equalsIgnoreCase(status)) return 0;

        int sent = 0;
        String sql = "select po.kode_brng, po.nama_obat, po.dosis, po.cara_pemberian, po.tgl_pemberian, po.status, po.waktu_simpan, "
                + "ifnull(po.nip_petugas1,'') nip_petugas1, "
                + "po.cek_jam1, po.cek_jam2, po.cek_jam3, po.cek_jam4, po.cek_jam5, po.cek_jam6, po.cek_jam7, po.cek_jam8, "
                + "po.jadwal_pemberian, po.jadwal_pemberian2, po.jadwal_pemberian3, po.jadwal_pemberian4, "
                + "po.jadwal_pemberian5, po.jadwal_pemberian6, po.jadwal_pemberian7, po.jadwal_pemberian8, "
                + "ifnull(po.ket1,'') ket1, ifnull(po.ket2,'') ket2, ifnull(po.ket3,'') ket3, ifnull(po.ket4,'') ket4, "
                + "ifnull(po.ket5,'') ket5, ifnull(po.ket6,'') ket6, ifnull(po.ket7,'') ket7, ifnull(po.ket8,'') ket8, "
                + "ifnull(ssmo.obat_code,'') obat_code, ifnull(ssmo.obat_system,'') obat_system, ifnull(ssmo.obat_display,'') obat_display, "
                + "ifnull(ssmo.route_code,'') route_code, ifnull(ssmo.route_system,'') route_system, ifnull(ssmo.route_display,'') route_display, "
                + "ifnull(ssmo.denominator_code,'') denominator_code, ifnull(ssmo.denominator_system,'') denominator_system, "
                + "ifnull(ssm.id_medication,'') id_medication "
                + "from pemberian_obat po "
                + "left join satu_sehat_mapping_obat ssmo on ssmo.kode_brng=po.kode_brng "
                + "left join satu_sehat_medication ssm on ssm.kode_brng=po.kode_brng "
                + "where po.no_rawat=? order by po.tgl_pemberian asc, po.waktu_simpan asc";
        try (PreparedStatement ps = kon.prepareStatement(sql)) {
            ps.setString(1, noRawat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String tgl = rs.getString("tgl_pemberian") == null ? "" : rs.getString("tgl_pemberian").trim();
                    String waktuSimpan = rs.getString("waktu_simpan") == null ? "" : rs.getString("waktu_simpan").trim();
                    String kodeBrng = rs.getString("kode_brng") == null ? "" : rs.getString("kode_brng").trim();
                    String obatCode = rs.getString("obat_code").trim();
                    String idMed = rs.getString("id_medication").trim();
                    if (idMed.isEmpty() && obatCode.isEmpty()) continue;

                    String namaObat = rs.getString("obat_display").trim();
                    if (namaObat.isEmpty()) namaObat = rs.getString("nama_obat") == null ? "" : rs.getString("nama_obat").trim();
                    String nip = rs.getString("nip_petugas1").trim();
                    String idPrak = "", nmPrak = "";
                    if (!nip.isEmpty()) {
                        try (PreparedStatement pp = kon.prepareStatement("select nama, no_ktp from pegawai where nik=? limit 1")) {
                            pp.setString(1, nip);
                            try (ResultSet rp = pp.executeQuery()) {
                                if (rp.next()) {
                                    nmPrak = rp.getString("nama") == null ? "" : rp.getString("nama").trim();
                                    String ktpP = rp.getString("no_ktp") == null ? "" : rp.getString("no_ktp").trim();
                                    if (!ktpP.isEmpty()) idPrak = cek.tampilIDParktisi(ktpP);
                                }
                            }
                        } catch (Exception ignored) {}
                    }

                    for (int slot = 1; slot <= 8; slot++) {
                        if (!"ya".equalsIgnoreCase(rs.getString("cek_jam" + slot))) continue;
                        String jam = rs.getString(slot == 1 ? "jadwal_pemberian" : "jadwal_pemberian" + slot);
                        if (jam == null || jam.trim().isEmpty()) continue;

                        boolean sudah = false;
                        try (PreparedStatement ck = kon.prepareStatement(
                                "select 1 from satu_sehat_medicationadministration where no_rawat=? and waktu_simpan=? and slot_ke=? and ifnull(id_medicationadministration,'')<>'' limit 1")) {
                            ck.setString(1, noRawat);
                            ck.setString(2, waktuSimpan);
                            ck.setInt(3, slot);
                            try (ResultSet rck = ck.executeQuery()) { sudah = rck.next(); }
                        } catch (Exception ignored) {}
                        if (sudah) continue;

                        String payload = SatuSehatKirimMedicationAdministration.buildMedicationAdministrationPayload(
                                "", noRawat, waktuSimpan, String.valueOf(slot),
                                tgl, jam.trim(), rs.getString("status"),
                                idMed, obatCode, rs.getString("obat_system").trim(), namaObat,
                                idP, nama, idEnc, idPrak == null ? "" : idPrak, nmPrak, "",
                                rs.getString("dosis"), rs.getString("cara_pemberian"), rs.getString("ket" + slot),
                                rs.getString("route_code").trim(), rs.getString("route_system").trim(), rs.getString("route_display").trim(),
                                rs.getString("denominator_code").trim(), rs.getString("denominator_system").trim());
                        String idMa = post(api, link, "MedicationAdministration", payload, log);
                        if (!idMa.isEmpty()) {
                            try (PreparedStatement w = kon.prepareStatement(
                                    "replace into satu_sehat_medicationadministration (no_rawat,kode_brng,tgl_pemberian,jam_pemberian,waktu_simpan,slot_ke,id_medicationadministration) values (?,?,?,?,?,?,?)")) {
                                w.setString(1, noRawat);
                                w.setString(2, kodeBrng);
                                w.setString(3, tgl);
                                w.setString(4, jam.trim());
                                w.setString(5, waktuSimpan);
                                w.setInt(6, slot);
                                w.setString(7, idMa);
                                w.executeUpdate();
                            } catch (Exception ignored) {}
                            sent++;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        if (sent == 0 && log != null) log.append("&nbsp;&nbsp;<i>Tidak ada MedicationAdministration baru.</i><br>");
        return sent;
    }
}
