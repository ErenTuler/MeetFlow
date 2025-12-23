import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

class Gorusme {
    int id;
    String tarih;
    String saat;
    String notlar;
    String sonrakiGorusmeTarihi;
    String sonrakiGorusmeSaati;

    public Gorusme(int id, String tarih, String saat, String notlar, String sonrakiGorusmeTarihi, String sonrakiGorusmeSaati) {
        this.id = id;
        this.tarih = tarih;
        this.saat = saat;
        this.notlar = notlar;
        this.sonrakiGorusmeTarihi = sonrakiGorusmeTarihi;
        this.sonrakiGorusmeSaati = sonrakiGorusmeSaati;
    }
}

class Kisi {
    int id;
    String adSoyad;
    String meslek;
    String telefon;
    String mail;
    String etiket;
    ArrayList<Gorusme> gorusmeleri = new ArrayList<>();
    int sonGorusmeID = 0;

    public Kisi(int id, String adSoyad, String meslek, String telefon, String mail, String etiket) {
        this.id = id;
        this.adSoyad = adSoyad;
        this.meslek = meslek;
        this.telefon = telefon;
        this.mail = mail;
        this.etiket = etiket;
    }
}

public class Main extends JFrame {

    private static final String YENI_DOSYA_ADI = "veriler_v4.txt";
    private static final String ESKI_DOSYA_ADI = "basictrack_data.txt";

    private ArrayList<Kisi> kisiDefteri = new ArrayList<>();
    private int sonKisiID = 0;

    private Set<String> tetiklenenAlarmlar = new HashSet<>();

    private JTable tblKisiler;
    private DefaultTableModel modelKisiler;
    private JTextField txtAd, txtMeslek, txtTel, txtMail, txtEtiket, txtAraKisi;
    private JComboBox<String> cmbKisiler;
    private JTable tblGorusmeler;
    private DefaultTableModel modelGorusmeler;
    private JTextField txtGorusmeTarih, txtGorusmeSaat, txtGorusmeNot;
    private JTextField txtSonrakiTarih, txtSonrakiSaat, txtAraGorusme;
    private JTable tblYaklasan;
    private DefaultTableModel modelYaklasan;

    public Main() {
        setTitle("MeetFlow: Kişisel CRM ve Akıllı Ajanda Yönetim Sistemi v1.0");
        setSize(1150, 750);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) { guvenliCikisYap(); }
        });

        setLocationRelativeTo(null);
        menuBarOlustur();

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Kişi Yönetimi", olusturKisiPaneli());
        tabbedPane.addTab("Görüşme Yönetimi", olusturGorusmePaneli());
        tabbedPane.addTab("Ajanda", olusturYaklasanPaneli());

        tabbedPane.addTab("Ayarlar ve Rapor", olusturAyarlarPaneli());

        tabbedPane.addChangeListener(e -> {
            gorusmeComboboxGuncelle();
            yaklasanGorusmeleriListele();
        });
        add(tabbedPane);

        baslangicVeriYuklemeIslemi();

        gununGorusmeleriniHatirlat();

        Timer timer = new Timer(20000, e -> kontrolEtVeUyar());
        timer.start();
    }

    private String formatDuzenle(String giris, boolean saatMi) {
        if (giris == null) return "";
        giris = giris.trim();
        if (saatMi) {
            giris = giris.replace(".", ":").replace(",", ":");
            if (giris.length() == 4 && !giris.contains(":")) {
                giris = giris.substring(0, 2) + ":" + giris.substring(2);
            }
            if (giris.length() == 1) giris = "0" + giris + ":00";
            else if (giris.length() == 2) giris = giris + ":00";
        } else {
            giris = giris.replace("/", ".").replace("-", ".");
        }
        return giris;
    }

    private boolean tarihGecerliMi(String tarih, String saat) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
        sdf.setLenient(false);
        try {
            if(saat.isEmpty()) saat = "00:00";
            sdf.parse(tarih + " " + saat);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void kontrolEtVeUyar() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
        Date simdi = new Date();

        for (Kisi k : kisiDefteri) {
            for (Gorusme g : k.gorusmeleri) {
                if (g.sonrakiGorusmeTarihi == null || g.sonrakiGorusmeTarihi.length() < 8) continue;

                String temizTarih = formatDuzenle(g.sonrakiGorusmeTarihi, false);
                String temizSaat = formatDuzenle(g.sonrakiGorusmeSaati, true);
                if(temizSaat.isEmpty()) temizSaat = "09:00";

                try {
                    Date hedefZaman = sdf.parse(temizTarih + " " + temizSaat);
                    long farkMilisaniye = hedefZaman.getTime() - simdi.getTime();
                    long farkDakika = farkMilisaniye / (60 * 1000);

                    if (farkDakika < 0) continue;

                    if (farkDakika <= 60) {
                        String alarmKey = g.id + "_60";
                        if (!tetiklenenAlarmlar.contains(alarmKey)) {
                            sagAltKoseUyariVer(k.adSoyad, "1 SAAT VEYA DAHA AZ", g.notlar, temizSaat, farkDakika);
                            tetiklenenAlarmlar.add(alarmKey);
                        }
                    }
                    if (farkDakika <= 30) {
                        String alarmKey = g.id + "_30";
                        if (!tetiklenenAlarmlar.contains(alarmKey)) {
                            sagAltKoseUyariVer(k.adSoyad, "30 DAKİKA VEYA DAHA AZ", g.notlar, temizSaat, farkDakika);
                            tetiklenenAlarmlar.add(alarmKey);
                        }
                    }
                } catch (Exception ex) { }
            }
        }
    }

    private void sagAltKoseUyariVer(String kisiAdi, String uyariTipi, String notlar, String saat, long tamDakika) {
        Toolkit.getDefaultToolkit().beep();
        JDialog uyari = new JDialog(this, "⚠️ ASİSTAN UYARISI");
        uyari.setLayout(new BorderLayout());
        uyari.setSize(400, 200);
        uyari.setAlwaysOnTop(true);
        uyari.setType(Window.Type.UTILITY);

        JPanel pnl = new JPanel(new GridLayout(5, 1, 5, 5));
        pnl.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        pnl.setBackground(new Color(255, 235, 235));

        JLabel lblBaslik = new JLabel("TOPLANTI YAKLAŞTI! (" + tamDakika + " dk kaldı)");
        lblBaslik.setFont(new Font("SansSerif", Font.BOLD, 16));
        lblBaslik.setForeground(Color.RED);
        lblBaslik.setHorizontalAlignment(SwingConstants.CENTER);

        pnl.add(lblBaslik);
        pnl.add(new JLabel("Kişi: " + kisiAdi));
        pnl.add(new JLabel("Saat: " + saat));
        pnl.add(new JLabel("Konu: " + notlar));
        pnl.add(new JLabel("Durum: " + uyariTipi));

        JButton btnOK = new JButton("Tamam, Anlaşıldı");
        btnOK.addActionListener(e -> uyari.dispose());
        btnOK.setBackground(Color.RED);
        btnOK.setForeground(Color.WHITE);

        uyari.add(pnl, BorderLayout.CENTER);
        uyari.add(btnOK, BorderLayout.SOUTH);

        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Rectangle ekran = ge.getMaximumWindowBounds();
        uyari.setLocation(ekran.x + ekran.width - uyari.getWidth() - 10, ekran.y + ekran.height - uyari.getHeight() - 10);
        uyari.setVisible(true);
    }

    private void menuBarOlustur() {
        JMenuBar menuBar = new JMenuBar();
        JMenu menuDosya = new JMenu("Dosya İşlemleri");
        JMenuItem itemKaydet = new JMenuItem("Kaydet");
        JMenuItem itemCSV = new JMenuItem("Excel Raporu Al (.csv)");
        JMenuItem itemCikis = new JMenuItem("Çıkış");
        itemKaydet.addActionListener(e -> verileriKaydet());
        itemCSV.addActionListener(e -> csvRaporuAl());
        itemCikis.addActionListener(e -> guvenliCikisYap());
        menuDosya.add(itemKaydet); menuDosya.addSeparator(); menuDosya.add(itemCSV); menuDosya.addSeparator(); menuDosya.add(itemCikis);
        setJMenuBar(menuBar);
    }

    private JPanel olusturKisiPaneli() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel panelUst = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panelUst.add(new JLabel("Kişi Ara:"));
        txtAraKisi = new JTextField(20);
        txtAraKisi.addKeyListener(new KeyAdapter() { public void keyReleased(KeyEvent e) { filtrele(tblKisiler, txtAraKisi.getText()); }});
        panelUst.add(txtAraKisi);
        panel.add(panelUst, BorderLayout.NORTH);

        String[] kolonlar = {"ID", "Ad Soyad", "Meslek", "Telefon", "Mail", "Etiket"};
        modelKisiler = new DefaultTableModel(kolonlar, 0) { @Override public boolean isCellEditable(int row, int column) { return false; }};
        tblKisiler = new JTable(modelKisiler);
        tblKisiler.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int row = tblKisiler.getSelectedRow();
                if (row != -1) {
                    txtAd.setText(getValue(tblKisiler, row, 1));
                    txtMeslek.setText(getValue(tblKisiler, row, 2));
                    txtTel.setText(getValue(tblKisiler, row, 3));
                    txtMail.setText(getValue(tblKisiler, row, 4));
                    txtEtiket.setText(getValue(tblKisiler, row, 5));
                }
            }
        });
        panel.add(new JScrollPane(tblKisiler), BorderLayout.CENTER);

        JPanel panelAlt = new JPanel(new GridLayout(3, 1));
        JPanel panelForm = new JPanel(new FlowLayout());
        txtAd = new JTextField(10); panelForm.add(new JLabel("Ad:")); panelForm.add(txtAd);
        txtMeslek = new JTextField(10); panelForm.add(new JLabel("Meslek:")); panelForm.add(txtMeslek);
        txtTel = new JTextField(10); panelForm.add(new JLabel("Tel:")); panelForm.add(txtTel);
        txtMail = new JTextField(10); panelForm.add(new JLabel("Mail:")); panelForm.add(txtMail);
        txtEtiket = new JTextField(10); panelForm.add(new JLabel("Etiket:")); panelForm.add(txtEtiket);

        JPanel panelButonlar = new JPanel(new FlowLayout());
        JButton btnEkle = new JButton("Kişi Ekle"); JButton btnGuncelle = new JButton("Seçili Kişiyi Güncelle"); JButton btnSil = new JButton("Seçili Kişiyi Sil"); JButton btnTemizle = new JButton("Temizle");
        btnEkle.addActionListener(e -> kisiEkleIslemi()); btnGuncelle.addActionListener(e -> kisiGuncelleIslemi()); btnSil.addActionListener(e -> kisiSilIslemi()); btnTemizle.addActionListener(e -> formTemizleKisi());
        panelButonlar.add(btnEkle); panelButonlar.add(btnGuncelle); panelButonlar.add(btnSil); panelButonlar.add(btnTemizle);
        panelAlt.add(panelForm); panelAlt.add(panelButonlar);
        panel.add(panelAlt, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel olusturGorusmePaneli() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel panelUst = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panelUst.add(new JLabel("Kişi Seçin:"));
        cmbKisiler = new JComboBox<>();
        cmbKisiler.addActionListener(e -> gorusmeTablosunuDoldur());
        panelUst.add(cmbKisiler);
        panelUst.add(new JLabel("   Görüşme Ara:"));
        txtAraGorusme = new JTextField(15);
        txtAraGorusme.addKeyListener(new KeyAdapter() { public void keyReleased(KeyEvent e) { filtrele(tblGorusmeler, txtAraGorusme.getText()); }});
        panelUst.add(txtAraGorusme);
        panel.add(panelUst, BorderLayout.NORTH);

        String[] kolonlar = {"G. ID", "Yapılan Tarih", "Saat", "Notlar", "Sonraki Plan Tarihi", "Plan Saati"};
        modelGorusmeler = new DefaultTableModel(kolonlar, 0) { @Override public boolean isCellEditable(int row, int column) { return false; }};
        tblGorusmeler = new JTable(modelGorusmeler);
        tblGorusmeler.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int row = tblGorusmeler.getSelectedRow();
                if (row != -1) {
                    txtGorusmeTarih.setText(getValue(tblGorusmeler, row, 1));
                    txtGorusmeSaat.setText(getValue(tblGorusmeler, row, 2));
                    txtGorusmeNot.setText(getValue(tblGorusmeler, row, 3));
                    txtSonrakiTarih.setText(getValue(tblGorusmeler, row, 4));
                    txtSonrakiSaat.setText(getValue(tblGorusmeler, row, 5));
                }
            }
        });
        panel.add(new JScrollPane(tblGorusmeler), BorderLayout.CENTER);

        JPanel panelAlt = new JPanel(new GridLayout(3, 1));
        JPanel panelForm = new JPanel(new FlowLayout());
        txtGorusmeTarih = new JTextField(7); txtGorusmeTarih.setText(new SimpleDateFormat("dd.MM.yyyy").format(new Date())); panelForm.add(new JLabel("Tarih:")); panelForm.add(txtGorusmeTarih);
        txtGorusmeSaat = new JTextField(4); txtGorusmeSaat.setText("09:00"); panelForm.add(new JLabel("Saat:")); panelForm.add(txtGorusmeSaat);
        txtGorusmeNot = new JTextField(15); panelForm.add(new JLabel("Not:")); panelForm.add(txtGorusmeNot);
        panelForm.add(new JLabel("| Plan -> Tarih:")); txtSonrakiTarih = new JTextField(7); panelForm.add(txtSonrakiTarih);
        panelForm.add(new JLabel("Saat:")); txtSonrakiSaat = new JTextField(4); panelForm.add(txtSonrakiSaat);

        JPanel panelButonlar = new JPanel();
        JButton btnEkle = new JButton("Görüşme Ekle"); JButton btnGuncelle = new JButton("Seçili Görüşmeyi Güncelle"); JButton btnSil = new JButton("Seçili Görüşmeyi Sil"); JButton btnTemizle = new JButton("Temizle");
        btnEkle.addActionListener(e -> gorusmeEkleIslemi()); btnGuncelle.addActionListener(e -> gorusmeGuncelleIslemi()); btnSil.addActionListener(e -> gorusmeSilIslemi());
        btnTemizle.addActionListener(e -> { txtGorusmeNot.setText(""); txtSonrakiTarih.setText(""); txtSonrakiSaat.setText(""); tblGorusmeler.clearSelection(); });
        panelButonlar.add(btnEkle); panelButonlar.add(btnGuncelle); panelButonlar.add(btnSil); panelButonlar.add(btnTemizle);
        panelAlt.add(panelForm); panelAlt.add(panelButonlar);
        panel.add(panelAlt, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel olusturYaklasanPaneli() {
        JPanel panel = new JPanel(new BorderLayout());
        String[] kolonlar = {"Planlanan Tarih", "Saat", "Kişi", "Eski Notlar"};
        modelYaklasan = new DefaultTableModel(kolonlar, 0);
        tblYaklasan = new JTable(modelYaklasan);
        JButton btnYenile = new JButton("Ajandayı Yenile (Bugün ve Sonrası)");
        btnYenile.addActionListener(e -> yaklasanGorusmeleriListele());
        panel.add(new JLabel("AJANDA: Yaklaşan Görüşmeler", SwingConstants.CENTER), BorderLayout.NORTH);
        panel.add(new JScrollPane(tblYaklasan), BorderLayout.CENTER);
        panel.add(btnYenile, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel olusturAyarlarPaneli() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.gridx = 0; gbc.gridy = 0; gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel lblBaslik = new JLabel("SİSTEM İŞLEMLERİ");
        lblBaslik.setFont(new Font("SansSerif", Font.BOLD, 20));
        lblBaslik.setHorizontalAlignment(SwingConstants.CENTER);
        panel.add(lblBaslik, gbc);

        gbc.gridy++;
        JButton btnKaydet = new JButton("💾 Tüm Verileri Kaydet");
        btnKaydet.setPreferredSize(new Dimension(250, 40));
        btnKaydet.addActionListener(e -> {
            verileriKaydet();
            JOptionPane.showMessageDialog(this, "Tüm veriler başarıyla veritabanına kaydedildi.");
        });
        panel.add(btnKaydet, gbc);

        gbc.gridy++;
        JButton btnRapor = new JButton("📊 Excel/CSV Raporu Oluştur");
        btnRapor.setPreferredSize(new Dimension(250, 40));
        btnRapor.setBackground(new Color(0, 120, 0));
        btnRapor.setForeground(Color.WHITE);
        btnRapor.addActionListener(e -> csvRaporuAl());
        panel.add(btnRapor, gbc);

        gbc.gridy++;
        JButton btnCikis = new JButton("❌ Güvenli Çıkış");
        btnCikis.setPreferredSize(new Dimension(250, 40));
        btnCikis.setBackground(Color.RED);
        btnCikis.setForeground(Color.WHITE);
        btnCikis.addActionListener(e -> guvenliCikisYap());
        panel.add(btnCikis, gbc);

        gbc.gridy++;
        JLabel lblBilgi = new JLabel("<html><center>Bu alandan verilerinizi yedekleyebilir<br>veya rapor alabilirsiniz.</center></html>");
        lblBilgi.setHorizontalAlignment(SwingConstants.CENTER);
        panel.add(lblBilgi, gbc);

        return panel;
    }

    private void kisiEkleIslemi() {
        if(txtAd.getText().isEmpty()) { JOptionPane.showMessageDialog(this, "İsim boş olamaz"); return; }
        sonKisiID++;
        Kisi k = new Kisi(sonKisiID, txtAd.getText(), txtMeslek.getText(), txtTel.getText(), txtMail.getText(), txtEtiket.getText());
        kisiDefteri.add(k); modelKisiler.addRow(new Object[]{k.id, k.adSoyad, k.meslek, k.telefon, k.mail, k.etiket});
        formTemizleKisi(); gorusmeComboboxGuncelle(); JOptionPane.showMessageDialog(this, "Kişi Eklendi!");
    }

    private void kisiGuncelleIslemi() {
        int row = tblKisiler.getSelectedRow(); if (row == -1) { JOptionPane.showMessageDialog(this, "Seçim yapın!"); return; }
        if(JOptionPane.showConfirmDialog(this, "Güncellensin mi?", "Onay", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        int modelRow = tblKisiler.convertRowIndexToModel(row); int id = Integer.parseInt(modelKisiler.getValueAt(modelRow, 0).toString());
        for (Kisi k : kisiDefteri) {
            if (k.id == id) {
                k.adSoyad = txtAd.getText(); k.meslek = txtMeslek.getText(); k.telefon = txtTel.getText(); k.mail = txtMail.getText(); k.etiket = txtEtiket.getText();
                modelKisiler.setValueAt(k.adSoyad, modelRow, 1); modelKisiler.setValueAt(k.meslek, modelRow, 2); modelKisiler.setValueAt(k.telefon, modelRow, 3);
                modelKisiler.setValueAt(k.mail, modelRow, 4); modelKisiler.setValueAt(k.etiket, modelRow, 5); break;
            }
        }
        gorusmeComboboxGuncelle(); yaklasanGorusmeleriListele();
    }

    private void kisiSilIslemi() {
        int row = tblKisiler.getSelectedRow(); if (row == -1) return;
        int modelRow = tblKisiler.convertRowIndexToModel(row); int id = Integer.parseInt(modelKisiler.getValueAt(modelRow, 0).toString());
        if (JOptionPane.showConfirmDialog(this, "Silinsin mi?", "Onay", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            kisiDefteri.removeIf(k -> k.id == id); modelKisiler.removeRow(modelRow); gorusmeComboboxGuncelle(); yaklasanGorusmeleriListele(); formTemizleKisi();
        }
    }

    private void gorusmeEkleIslemi() {
        Kisi secilen = seciliKisiyiBul(); if (secilen == null) { JOptionPane.showMessageDialog(this, "Kişi seçin!"); return; }

        String tarih = formatDuzenle(txtGorusmeTarih.getText(), false);
        String saat = formatDuzenle(txtGorusmeSaat.getText(), true);
        String sonTarih = formatDuzenle(txtSonrakiTarih.getText(), false);
        String sonSaat = formatDuzenle(txtSonrakiSaat.getText(), true);

        if(saat.isEmpty()) saat = "09:00";
        if(!sonTarih.isEmpty() && sonSaat.isEmpty()) sonSaat = "09:00";

        if (!tarihGecerliMi(tarih, saat)) {
            JOptionPane.showMessageDialog(this, "HATA: Görüşme Tarihi/Saati hatalı formatta!", "Hata", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!sonTarih.isEmpty() && !tarihGecerliMi(sonTarih, sonSaat)) {
            JOptionPane.showMessageDialog(this, "HATA: Planlanan Tarih/Saat hatalı formatta!", "Hata", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (JOptionPane.showConfirmDialog(this, "Görüşme eklensin mi?", "Onay", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            secilen.sonGorusmeID++;
            Gorusme g = new Gorusme(secilen.sonGorusmeID, tarih, saat, txtGorusmeNot.getText(), sonTarih, sonSaat);
            secilen.gorusmeleri.add(g);
            gorusmeTablosunuDoldur(); yaklasanGorusmeleriListele();
            kontrolEtVeUyar();
            txtGorusmeNot.setText(""); txtSonrakiTarih.setText(""); txtSonrakiSaat.setText("");
        }
    }

    private void gorusmeGuncelleIslemi() {
        int row = tblGorusmeler.getSelectedRow(); if (row == -1) { JOptionPane.showMessageDialog(this, "Seçim yapın!"); return; }
        Kisi secilenKisi = seciliKisiyiBul(); if (secilenKisi == null) return;
        int modelRow = tblGorusmeler.convertRowIndexToModel(row); int gID = Integer.parseInt(modelGorusmeler.getValueAt(modelRow, 0).toString());

        String tarih = formatDuzenle(txtGorusmeTarih.getText(), false);
        String saat = formatDuzenle(txtGorusmeSaat.getText(), true);
        String sonTarih = formatDuzenle(txtSonrakiTarih.getText(), false);
        String sonSaat = formatDuzenle(txtSonrakiSaat.getText(), true);

        if(JOptionPane.showConfirmDialog(this, "Güncellensin mi?", "Onay", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        for (Gorusme g : secilenKisi.gorusmeleri) {
            if (g.id == gID) {
                g.tarih = tarih; g.saat = saat; g.notlar = txtGorusmeNot.getText();
                g.sonrakiGorusmeTarihi = sonTarih; g.sonrakiGorusmeSaati = sonSaat;
                modelGorusmeler.setValueAt(g.tarih, modelRow, 1); modelGorusmeler.setValueAt(g.saat, modelRow, 2); modelGorusmeler.setValueAt(g.notlar, modelRow, 3);
                modelGorusmeler.setValueAt(g.sonrakiGorusmeTarihi, modelRow, 4); modelGorusmeler.setValueAt(g.sonrakiGorusmeSaati, modelRow, 5);
                tetiklenenAlarmlar.remove(g.id + "_60"); tetiklenenAlarmlar.remove(g.id + "_30");
                break;
            }
        }
        yaklasanGorusmeleriListele(); kontrolEtVeUyar(); JOptionPane.showMessageDialog(this, "Güncellendi!");
    }

    private void gorusmeSilIslemi() {
        int row = tblGorusmeler.getSelectedRow(); if (row == -1) return;
        int gID = Integer.parseInt(tblGorusmeler.getValueAt(row, 0).toString());
        Kisi secilen = seciliKisiyiBul();
        if (secilen != null && JOptionPane.showConfirmDialog(this, "Silinsin mi?", "Onay", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            secilen.gorusmeleri.removeIf(g -> g.id == gID); gorusmeTablosunuDoldur(); yaklasanGorusmeleriListele();
        }
    }

    private void yaklasanGorusmeleriListele() {
        modelYaklasan.setRowCount(0);
        ArrayList<Object[]> ajanda = new ArrayList<>();

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
        Date simdi = new Date();

        for (Kisi k : kisiDefteri) {
            for (Gorusme g : k.gorusmeleri) {
                if (g.sonrakiGorusmeTarihi == null || g.sonrakiGorusmeTarihi.trim().isEmpty()) continue;

                String duzgunTarih = formatDuzenle(g.sonrakiGorusmeTarihi, false);
                String duzgunSaat = formatDuzenle(g.sonrakiGorusmeSaati, true);

                if (duzgunSaat.isEmpty()) duzgunSaat = "23:59";

                try {
                    Date planTarihi = sdf.parse(duzgunTarih + " " + duzgunSaat);
                    if (planTarihi.after(simdi) || planTarihi.equals(simdi)) {
                        long siralamaSkoru = planTarihi.getTime();
                        ajanda.add(new Object[]{siralamaSkoru, g.sonrakiGorusmeTarihi, g.sonrakiGorusmeSaati, k.adSoyad, g.notlar});
                    }
                } catch (Exception e) { }
            }
        }

        ajanda.sort(Comparator.comparingLong(obj -> (long) obj[0]));
        for (Object[] satir : ajanda) {
            modelYaklasan.addRow(new Object[]{satir[1], satir[2], satir[3], satir[4]});
        }
    }

    private void formTemizleKisi() { txtAd.setText(""); txtMeslek.setText(""); txtTel.setText(""); txtMail.setText(""); txtEtiket.setText(""); tblKisiler.clearSelection(); }
    private void filtrele(JTable tablo, String metin) {
        TableRowSorter<DefaultTableModel> tr = new TableRowSorter<>((DefaultTableModel) tablo.getModel());
        tablo.setRowSorter(tr);
        if (metin.trim().length() == 0) tr.setRowFilter(null); else try { tr.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(metin))); } catch (Exception e) {}
    }
    private String getValue(JTable tbl, int row, int col) { Object val = tbl.getValueAt(row, col); return val == null ? "" : val.toString(); }
    private void gorusmeComboboxGuncelle() { cmbKisiler.removeAllItems(); for (Kisi k : kisiDefteri) cmbKisiler.addItem(k.id + " - " + k.adSoyad); }
    private Kisi seciliKisiyiBul() { if (cmbKisiler.getSelectedItem() == null) return null; try { int id = Integer.parseInt(((String) cmbKisiler.getSelectedItem()).split(" - ")[0]); for (Kisi k : kisiDefteri) if (k.id == id) return k; } catch (Exception e) {} return null; }
    private void gorusmeTablosunuDoldur() { modelGorusmeler.setRowCount(0); Kisi k = seciliKisiyiBul(); if (k != null) for (Gorusme g : k.gorusmeleri) modelGorusmeler.addRow(new Object[]{g.id, g.tarih, g.saat, g.notlar, g.sonrakiGorusmeTarihi, g.sonrakiGorusmeSaati}); }

    private void guvenliCikisYap() {
        Object[] secenekler = {"Kaydet ve Çık", "Kaydetmeden Çık", "İptal"};
        int secim = JOptionPane.showOptionDialog(this, "Çıkış yapılıyor.", "Çıkış", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE, null, secenekler, secenekler[0]);
        if (secim == 0) { verileriKaydet(); System.exit(0); } else if (secim == 1) System.exit(0);
    }

    private void baslangicVeriYuklemeIslemi() {
        File yeniDosya = new File(YENI_DOSYA_ADI); File eskiDosya = new File(ESKI_DOSYA_ADI);
        if (yeniDosya.exists()) verileriYukle(YENI_DOSYA_ADI, false);
        else if (eskiDosya.exists()) if (JOptionPane.showConfirmDialog(this, "Eski veriler dönüştürülsün mü?", "Veri Kurtarma", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) { verileriYukle(ESKI_DOSYA_ADI, true); verileriKaydet(); }
    }

    private void verileriKaydet() {
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(YENI_DOSYA_ADI), StandardCharsets.UTF_8))) {
            writer.write(sonKisiID + "\n" + kisiDefteri.size() + "\n");
            for (Kisi k : kisiDefteri) {
                writer.write(k.id + "\n" + k.adSoyad + "\n" + k.meslek + "\n" + k.telefon + "\n" + k.mail + "\n" + k.etiket + "\n" + k.sonGorusmeID + "\n" + k.gorusmeleri.size() + "\n");
                for (Gorusme g : k.gorusmeleri) writer.write(g.id + "\n" + g.tarih + "\n" + g.saat + "\n" + g.notlar + "\n" + (g.sonrakiGorusmeTarihi.isEmpty() ? " " : g.sonrakiGorusmeTarihi) + "\n" + (g.sonrakiGorusmeSaati == null || g.sonrakiGorusmeSaati.isEmpty() ? " " : g.sonrakiGorusmeSaati) + "\n");
            }
        } catch (IOException e) { JOptionPane.showMessageDialog(this, "Kaydetme Hatası: " + e.getMessage()); }
    }

    private void verileriYukle(String dosyaAdi, boolean eskiSurumMu) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(dosyaAdi), StandardCharsets.UTF_8))) {
            kisiDefteri.clear(); modelKisiler.setRowCount(0);
            String line = reader.readLine(); if (line == null) return; sonKisiID = Integer.parseInt(line.trim()); int kisiSayisi = Integer.parseInt(reader.readLine().trim());
            for (int i = 0; i < kisiSayisi; i++) {
                int id = Integer.parseInt(reader.readLine().trim()); String ad = reader.readLine(); String meslek = reader.readLine(); String tel = reader.readLine(); String mail = reader.readLine(); String etiket = reader.readLine(); int sGID = Integer.parseInt(reader.readLine().trim()); int gSayisi = Integer.parseInt(reader.readLine().trim());
                Kisi k = new Kisi(id, ad, meslek, tel, mail, etiket); k.sonGorusmeID = sGID;
                for (int j = 0; j < gSayisi; j++) {
                    int gID = Integer.parseInt(reader.readLine().trim()); String gTarih = reader.readLine(); String gSaat = eskiSurumMu ? "09:00" : reader.readLine(); String gNot = reader.readLine(); String gSonraki = reader.readLine(); if (gSonraki != null && gSonraki.equals(" ")) gSonraki = ""; String gSonrakiSaat = eskiSurumMu ? "" : reader.readLine(); if (gSonrakiSaat != null && gSonrakiSaat.equals(" ")) gSonrakiSaat = "";
                    k.gorusmeleri.add(new Gorusme(gID, gTarih, gSaat, gNot, gSonraki, gSonrakiSaat));
                }
                kisiDefteri.add(k); modelKisiler.addRow(new Object[]{k.id, k.adSoyad, k.meslek, k.telefon, k.mail, k.etiket});
            }
            gorusmeComboboxGuncelle(); yaklasanGorusmeleriListele();
        } catch (Exception e) { JOptionPane.showMessageDialog(this, "Yükleme Hatası: " + e.getMessage()); }
    }

    private void gununGorusmeleriniHatirlat() {
        SimpleDateFormat sdfDate = new SimpleDateFormat("dd.MM.yyyy");
        String bugunTarih = sdfDate.format(new Date());

        StringBuilder mesaj = new StringBuilder();
        int sayac = 0;

        for (Kisi k : kisiDefteri) {
            for (Gorusme g : k.gorusmeleri) {
                if (g.sonrakiGorusmeTarihi == null || g.sonrakiGorusmeTarihi.trim().isEmpty()) continue;
                String planTarihi = formatDuzenle(g.sonrakiGorusmeTarihi, false);
                if (planTarihi.equals(bugunTarih)) {
                    String saat = (g.sonrakiGorusmeSaati == null || g.sonrakiGorusmeSaati.isEmpty()) ? "Saat Belirsiz" : g.sonrakiGorusmeSaati;
                    mesaj.append("• ").append(k.adSoyad).append(" (").append(saat).append(")\n");
                    sayac++;
                }
            }
        }
        if (sayac > 0) {
            Toolkit.getDefaultToolkit().beep();
            JOptionPane.showMessageDialog(this, "Bugün (" + bugunTarih + ") toplam " + sayac + " adet görüşmeniz var:\n\n" + mesaj, "GÜNLÜK HATIRLATMA", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void csvRaporuAl() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Excel Raporu (CSV) Olarak Kaydet");
        fileChooser.setFileFilter(new FileNameExtensionFilter("CSV Dosyaları (*.csv)", "csv"));
        fileChooser.setSelectedFile(new File("MeetFlow_Raporu.csv")); // Varsayılan isim

        int userSelection = fileChooser.showSaveDialog(this);

        if (userSelection == JFileChooser.APPROVE_OPTION) {
            File fileToSave = fileChooser.getSelectedFile();


            if (!fileToSave.getAbsolutePath().endsWith(".csv")) {
                fileToSave = new File(fileToSave.getAbsolutePath() + ".csv");
            }

            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(fileToSave), "windows-1254"))) {
                writer.write("ID;Ad Soyad;Meslek;Telefon;Mail\n");
                for (Kisi k : kisiDefteri) {
                    writer.write(k.id + ";" + k.adSoyad + ";" + k.meslek + ";" + k.telefon + ";" + k.mail + "\n");
                }
                JOptionPane.showMessageDialog(this, "Rapor başarıyla oluşturuldu:\n" + fileToSave.getAbsolutePath());
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Hata oluştu: " + e.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        try { for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; } } catch (Exception e) { }
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}