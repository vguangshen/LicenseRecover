import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.*;

final class DesktopWorkspace extends JPanel {
    private static final Color INK = new Color(0x183933), GREEN = new Color(0x096950),
            RAIL = new Color(0xf3f7f6), LINE = new Color(0xe1eae6), MUTED = new Color(0x60716d);
    private static final String[] NAMES = {"单个应用","批量管理","备份中心","操作日志"};
    private final File home;
    private final JPanel pages = new JPanel(new CardLayout());
    private final JLabel title = new JLabel(), count = new JLabel();
    private final JButton update = new JButton("检查更新");
    private boolean newerVersion;
    private final DefaultTableModel copies = new DefaultTableModel(new String[]{"软件目录","备份时间","副本名称"},0) {
        public boolean isCellEditable(int r,int c) { return false; }
    };
    private final JTable table = new JTable(copies);
    private int request;

    DesktopWorkspace(File home, JComponent single, JComponent batch, JComponent logs,
                     JLabel status, JLabel badge, Runnable backup) {
        super(new BorderLayout());
        this.home = home;
        JPanel rail = new JPanel(new BorderLayout());
        rail.setBackground(RAIL);
        rail.setBorder(new EmptyBorder(22,12,18,12));
        rail.setPreferredSize(new Dimension(184,1));
        JLabel brand = new JLabel("LicenseRecover", new Glyph(4), SwingConstants.LEFT);
        brand.setIconTextGap(9);
        brand.setFont(new Font("Segoe UI",Font.BOLD,17));
        brand.setForeground(INK);
        brand.setBorder(new EmptyBorder(0,6,36,0));
        JPanel navigation = new JPanel(new GridLayout(4,1,0,6));
        navigation.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(brand,BorderLayout.NORTH);
        top.add(navigation);
        rail.add(top,BorderLayout.NORTH);
        JLabel version = new JLabel("  v"+LicenseRecoverModernGUIGitHubUpdateService.readCurrentVersion(home));
        version.setForeground(MUTED);
        rail.add(version,BorderLayout.SOUTH);
        add(rail,BorderLayout.WEST);

        JPanel body = new JPanel(new BorderLayout(0,18));
        body.setBorder(new EmptyBorder(18,22,12,22));
        JPanel header = new JPanel(new BorderLayout());
        title.setFont(title.getFont().deriveFont(Font.BOLD,23f));
        title.setForeground(INK);
        header.add(title);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));
        badge.setOpaque(true);
        badge.setBackground(new Color(0x687875));
        badge.setForeground(Color.WHITE);
        badge.setBorder(new EmptyBorder(4,10,4,10));
        actions.add(badge);
        JButton create = new JButton("整目录备份",new Glyph(2));
        create.setBackground(GREEN);
        create.setForeground(Color.WHITE);
        create.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        create.setBorder(new EmptyBorder(8,15,8,15));
        create.addActionListener(e -> { backup.run(); refresh(); });
        actions.add(create);
        JButton open = new JButton("打开备份目录");
        open.addActionListener(e -> openFolder(null));
        actions.add(open);
        header.add(actions,BorderLayout.EAST);
        body.add(header,BorderLayout.NORTH);
        pages.add(single,NAMES[0]);
        pages.add(batch,NAMES[1]);
        pages.add(backupPage(),NAMES[2]);
        pages.add(logs,NAMES[3]);
        body.add(pages);
        add(body);
        ButtonGroup group = new ButtonGroup();
        for(int i=0;i<NAMES.length;i++) {
            final int index=i;
            JToggleButton b = new JToggleButton(NAMES[i],new Glyph(i));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setIconTextGap(12);
            b.setContentAreaFilled(false);
            b.setOpaque(true);
            b.setBorder(new EmptyBorder(12,16,12,10));
            b.setBackground(RAIL);
            b.setForeground(INK);
            b.addItemListener(e -> {
                b.setBackground(b.isSelected()?new Color(0xd9ece5):RAIL);
                b.setForeground(b.isSelected()?GREEN:INK);
                if(!b.isSelected()) return;
                ((CardLayout)pages.getLayout()).show(pages,NAMES[index]);
                title.setText(NAMES[index]);
                badge.setVisible(index==0);
                if(index==2) refresh();
            });
            group.add(b);
            navigation.add(b);
            if(i==0)b.setSelected(true);
        }
        JPanel bar = new JPanel(new BorderLayout(12,0));
        bar.setName("LicenseRecoverUpdateControl");
        bar.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,LINE),new EmptyBorder(6,2,0,0)));
        update.setContentAreaFilled(false);
        update.setForeground(GREEN);
        update.setIcon(new Glyph(5));
        update.addActionListener(e -> {
            if (newerVersion) LicenseRecoverModernGUILauncher.main(new String[]{"--update-only"});
            else checkVersion();
        });
        bar.add(status);
        bar.add(update,BorderLayout.EAST);
        body.add(bar,BorderLayout.SOUTH);
        surface(body);
    }

    private static void surface(Component c) {
        if(c instanceof JPanel || c instanceof JViewport || c instanceof JCheckBox || c instanceof JRadioButton)
            c.setBackground(Color.WHITE);
        if(c instanceof JScrollPane) {
            ((JScrollPane)c).setBorder(new LineBorder(LINE));
            ((JScrollPane)c).getVerticalScrollBar().setUnitIncrement(18);
        }
        if(c instanceof JPanel && ((JPanel)c).getBorder() instanceof TitledBorder) {
            TitledBorder t=(TitledBorder)((JPanel)c).getBorder();
            t.setTitleColor(INK);
            t.setBorder(new LineBorder(LINE,1,true));
        }
        if(c instanceof Container) for(Component child:((Container)c).getComponents())surface(child);
    }

    private JPanel backupPage() {
        JPanel panel = new JPanel(new BorderLayout(0,14));
        JPanel tools = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        JButton reload = new JButton("刷新"), open = new JButton("查看副本");
        reload.addActionListener(e -> refresh());
        open.setEnabled(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> open.setEnabled(table.getSelectedRow()>=0));
        open.addActionListener(e -> {
            int row=table.getSelectedRow();
            if(row>=0)openFolder((String)table.getValueAt(row,2));
        });
        buttons.add(reload);
        buttons.add(open);
        count.setForeground(MUTED);
        tools.add(count);
        tools.add(buttons,BorderLayout.EAST);
        panel.add(tools,BorderLayout.NORTH);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(38);
        table.setShowVerticalLines(false);
        table.setGridColor(LINE);
        table.setSelectionBackground(new Color(0xd9ece5));
        table.setSelectionForeground(INK);
        table.getTableHeader().setPreferredSize(new Dimension(0,36));
        table.getColumnModel().getColumn(2).setPreferredWidth(230);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        panel.add(scroll);
        JLabel path=new JLabel(new File(home,"backups").toString());
        path.setForeground(MUTED);
        panel.add(path,BorderLayout.SOUTH);
        return panel;
    }

    private void openFolder(String name) {
        try {
            Path root = ApplicationFolderBackup.destination(home.toPath());
            Path dir = name==null ? Files.createDirectories(root) : root.resolve(name);
            if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||!dir.toRealPath().equals(dir))
                throw new java.io.IOException("目录已移动或不可用");
            Desktop.getDesktop().open(dir.toFile());
        } catch(Exception e) {
            JOptionPane.showMessageDialog(this,e.getMessage(),"无法打开目录",JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refresh() {
        final int id=++request;
        count.setText("正在读取副本…");
        new SwingWorker<List<String[]>,Void>() {
            protected List<String[]> doInBackground() throws Exception {
                Path root=ApplicationFolderBackup.destination(home.toPath());
                List<String[]> items=new ArrayList<>();
                Pattern pattern=Pattern.compile("(.+)_(\\d{4})(\\d{2})(\\d{2})-(\\d{2})(\\d{2})(\\d{2})-(\\d{3})_[0-9a-f]{8}");
                if(Files.notExists(root))return items;
                try(DirectoryStream<Path> entries=Files.newDirectoryStream(root)) {
                    for(Path p:entries) {
                        String name=p.getFileName().toString();
                        Matcher m=pattern.matcher(name);
                        if(!m.matches()||!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))continue;
                        String time=m.replaceFirst("$2-$3-$4 $5:$6:$7.$8");
                        items.add(new String[]{m.group(1),time,name});
                    }
                }
                items.sort((a,b)->b[1].compareTo(a[1]));
                return items;
            }
            protected void done() {
                if(id!=request)return;
                copies.setRowCount(0);
                try {
                    for(String[] row:get())copies.addRow(row);
                    count.setText(copies.getRowCount()==0?"暂无副本，点击右上角整目录备份":"共 "+copies.getRowCount()+" 份目录副本");
                } catch(Exception ex) {count.setText("读取失败，请检查目录权限后刷新");}
            }
        }.execute();
    }

    void checkVersion() {
        checkVersion(() -> LicenseRecoverModernGUIGitHubUpdateService.checkLatest(home));
    }

    void checkVersion(java.util.concurrent.Callable<LicenseRecoverModernGUIUpdateInfo> lookup) {
        if(!update.isEnabled())return;
        newerVersion = false;
        update.setText("正在检查更新…");
        update.setEnabled(false);
        new SwingWorker<LicenseRecoverModernGUIUpdateInfo,Void>() {
            protected LicenseRecoverModernGUIUpdateInfo doInBackground() throws Exception {
                return lookup.call();
            }
            protected void done() {
                try {
                    LicenseRecoverModernGUIUpdateInfo info=get();
                    newerVersion = info.isUpdateAvailable();
                    update.setText(newerVersion?"发现新版 v"+info.latestVersion+"，点击更新":"已是最新版本");
                } catch(Exception ex) {update.setText("检查失败，点击重试");}
                update.setToolTipText(newerVersion?"打开现有更新流程":"重新检查 GitHub 正式版本");
                update.setEnabled(true);
            }
        }.execute();
    }

    private static final class Glyph implements Icon {
        final int type;
        Glyph(int type){this.type=type;}
        public int getIconWidth(){return 20;}
        public int getIconHeight(){return 20;}
        public void paintIcon(Component c,Graphics g,int x,int y) {
            Graphics2D p=(Graphics2D)g.create();
            p.translate(x,y);
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            p.setStroke(new BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            p.setColor(c.getForeground());
            switch(type) {
                case 0:p.drawRoundRect(2,3,16,12,3,3);p.drawLine(7,18,13,18);break;
                case 1:for(int i=0;i<4;i++)p.drawRoundRect(2+i%2*9,2+i/2*9,6,6,2,2);break;
                case 2:p.drawRect(2,3,16,4);p.drawRect(4,7,12,10);p.drawLine(8,10,12,10);break;
                case 3:p.drawRect(4,2,12,16);for(int i=6;i<16;i+=4)p.drawLine(7,i,13,i);break;
                case 4:p.setColor(GREEN);p.fillRoundRect(0,0,20,20,8,8);p.setColor(Color.WHITE);
                    p.drawPolyline(new int[]{5,9,15},new int[]{10,14,6},3);break;
                default:p.drawArc(3,3,14,14,40,290);p.drawPolyline(new int[]{12,17,17},new int[]{6,6,1},3);
            }
            p.dispose();
        }
    }
}
