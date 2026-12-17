import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/** UI regression: model indices stay stable while evidence becomes immediately visible. */
public final class LicenseRecoverBatchEvidenceTableTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        SwingUtilities.invokeAndWait(() -> {
            try { inspectTable(args); }
            catch (Exception failure) { throw new RuntimeException(failure); }
        });
        System.out.println("PASS: entry, native and Patch statuses stay distinct; sorted evidence and tooltips");
    }

    private static void inspectTable(String[] args) throws Exception {
        Class<?> failedRow=Class.forName("LicenseRecoverModernGUI$BatchScanInspection");
        Method failed=failedRow.getDeclaredMethod("failed",File.class,String.class);failed.setAccessible(true);
        Object failure=failed.invoke(null,new File("synthetic-timeout"),"synthetic timeout; no authorization verdict");
        Field failedCells=failedRow.getDeclaredField("cells");failedCells.setAccessible(true);
        Object[] diagnosticCells=(Object[])failedCells.get(failure);
        check("检测失败".equals(diagnosticCells[7]) && String.valueOf(diagnosticCells[8]).contains("no authorization verdict"),
                "timeout and error reason must occupy the visible evidence column");
        Object gui = LicenseRecoverModernGUI.class.getDeclaredConstructor().newInstance();
        Method create = LicenseRecoverModernGUI.class.getDeclaredMethod("buildBatchPanel");
        create.setAccessible(true);
        JPanel panel = (JPanel) create.invoke(gui);
        JPanel results = (JPanel) ((java.awt.BorderLayout) panel.getLayout())
                .getLayoutComponent(java.awt.BorderLayout.CENTER);
        javax.swing.JLabel legend = (javax.swing.JLabel) results.getComponent(1);
        check(legend.getText().contains("绿色=入口可用")
                        && legend.getText().contains("蓝色=局部或原生证据")
                        && legend.getText().contains("紫色=Patch 证据")
                        && legend.getText().contains("白色=原生无效或无本地授权记录")
                        && legend.getText().contains("琥珀=入口拒绝"),
                "visible legend must agree with independent evidence categories");
        Field field = LicenseRecoverModernGUI.class.getDeclaredField("batchTable");
        field.setAccessible(true);
        JTable table = (JTable) field.get(gui);
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        check(table.convertColumnIndexToModel(2) == 8, "authorization state must immediately follow application");
        check(table.convertColumnIndexToModel(3) == 12 && table.convertColumnIndexToModel(4) == 13
                        && table.convertColumnIndexToModel(5) == 9, "evidence, peers and reason remain visible");
        check("当前入口状态".equals(table.getColumnName(2)) && "代码证据".equals(table.getColumnName(3))
                        && "同系列识别".equals(table.getColumnName(4))
                        && "本次操作复核 / 扫描证据".equals(table.getColumnName(5)),
                "visible column headers must describe evidence");
        check("当前入口状态".equals(model.getColumnName(8))
                        && "本次操作复核 / 扫描证据".equals(model.getColumnName(9)),
                "inspection model indices must remain compatible");
        check(model.getColumnClass(0) == Boolean.class && model.isCellEditable(0, 0)
                        && !model.isCellEditable(0, 8), "recovery checkbox edit contract remains unchanged");
        String[] statuses = {
            LicenseRecoverLicenseState.nativeVerification(true, "synthetic native result").display(),
            LicenseRecoverLicenseState.authorizationAcceptance("synthetic audited current predicate").display(),
            LicenseRecoverLicenseState.codeComparison(true, "synthetic reviewed pair").display(),
            LicenseRecoverLicenseState.nativeVerification(false, "synthetic native invalid").display(),
            LicenseRecoverLicenseState.unverified("configuration exists").display(),
            LicenseRecoverLicenseState.scanError("synthetic read error").display(),
            LicenseRecoverLicenseState.authorizationRejection("synthetic audited complete entry rejection",
                    LicenseRecoverLicenseState.LocalCondition.NO_RECORD).display(),
            LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                    "synthetic audited local authorization conditions passed").display(),
            LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                    "synthetic no local authorization record").display(),
            LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.SATISFIED_EXCEPT_MACHINE,
                    "synthetic audited local conditions passed except machine identity").display()
        };
        String[] names = {"Z-native", "A-entry", "B-patch", "C-invalid", "D-unknown", "E-error", "F-entry-rejected",
                "G-local-passed", "H-no-local-record", "I-local-passed-except-machine"};
        for (int i = 0; i < statuses.length; i++) {
            Object[] row = new Object[13];
            java.util.Arrays.fill(row, "—");
            row[0] = Boolean.FALSE; row[1] = names[i]; row[8] = statuses[i];
            row[9] = "synthetic-current-evidence-" + i;
            row[12] = "synthetic-code-evidence-"+i;
            model.addRow(row);
        }
        table.getRowSorter().setSortKeys(Collections.singletonList(new RowSorter.SortKey(1, SortOrder.ASCENDING)));
        table.setSize(1120, 300);
        table.doLayout();
        Color nativeBlue = color(table, 0, 2);
        Color acceptedGreen = color(table, 1, 2);
        Color patchPurple = color(table, 2, 2);
        check(new Color(205, 239, 210).equals(acceptedGreen)
                        && new Color(224, 236, 250).equals(nativeBlue)
                        && new Color(236, 230, 247).equals(patchPurple),
                "only the accepted entry is green; native and Patch evidence stay distinct");
        check("授权可用".equals(statuses[1]) && statuses[0].contains("入口待核")
                        && statuses[2].contains("入口待核")
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[0])
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[2]),
                "native and Patch evidence do not claim complete entry acceptance or trigger recovery");
        check(Color.WHITE.equals(color(table, 3, 2)) && statuses[3].contains("其他方式待核"),
                "native invalidity remains white without claiming all entry paths reject");
        check(new Color(241, 243, 246).equals(color(table, 4, 2)), "unknown evidence remains gray");
        check(new Color(165, 45, 45).equals(color(table, 5, 2)), "read error remains red");
        check(new Color(255, 244, 214).equals(color(table, 6, 2)),
                "audited entry rejection is amber, not native-invalid white");
        Color localBlue = new Color(224, 236, 250);
        check(localBlue.equals(color(table, 7, 2)) && statuses[7].contains("入口待核")
                        && !statuses[1].equals(statuses[7])&&!LicenseRecoverLicenseState.selectedByDefault(statuses[7]),
                "passed local conditions remain visually separate from accepted entries and avoid automatic recovery");
        check(Color.WHITE.equals(color(table, 8, 2)) && !statuses[3].equals(statuses[8])
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[8]),
                "no local record displays white but requires explicit selection because other paths may accept");
        check(LicenseRecoverLicenseState.selectedByDefault(statuses[6])
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[3])
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[4]),
                "only complete reviewed entry rejection is preselected; native invalidity and unknown are not");
        check(localBlue.equals(color(table, 9, 2)) && statuses[9].contains("机器标识未匹配")
                        && !LicenseRecoverLicenseState.selectedByDefault(statuses[9]),
                "local conditions except machine identity remain blue and avoid automatic recovery");
        check(acceptedGreen.equals(color(table, 1, 0)), "checkbox uses the sorted row's evidence color");
        int acceptedViewRow = table.convertRowIndexToView(1);
        table.setRowSelectionInterval(acceptedViewRow, acceptedViewRow);
        check(acceptedGreen.equals(color(table, 1, 2)), "selection must not conceal evidence colors");
        java.awt.Rectangle cell = table.getCellRect(acceptedViewRow, 2, true);
        check(cell.x < 250, "authorization state starts inside the first viewport");
        String tooltip = table.getToolTipText(new MouseEvent(table, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, cell.x + 2, cell.y + 2, 0, false));
        check(tooltip.contains("按当前只读证据归为授权可用")
                        && tooltip.contains("synthetic-current-evidence-1")&&tooltip.contains("synthetic-code-evidence-1"),
                "sorted acceptance tooltip must include precise scope and current detection reason");
        int localViewRow=table.convertRowIndexToView(7);
        java.awt.Rectangle localCell=table.getCellRect(localViewRow,2,true);
        String localTooltip=table.getToolTipText(new MouseEvent(table,MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(),0,localCell.x+2,localCell.y+2,0,false));
        check(localTooltip.contains("本地授权条件有独立证据")
                        && localTooltip.contains("完整网站入口待核")
                        && localTooltip.contains("原生授权与代码来源见各自证据列")
                        && !localTooltip.contains("Patch 来源待核"),
                "a blue local result explains its limited scope without presuming other evidence channels");
        int nativeViewRow=table.convertRowIndexToView(0);
        java.awt.Rectangle nativeCell=table.getCellRect(nativeViewRow,2,true);
        String nativeTooltip=table.getToolTipText(new MouseEvent(table,MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(),0,nativeCell.x+2,nativeCell.y+2,0,false));
        check(nativeTooltip.contains("原生校验独立通过")&&nativeTooltip.contains("完整网站入口待核"),
                "a native-only result explains its limited scope");
        int patchViewRow=table.convertRowIndexToView(2);
        java.awt.Rectangle patchCell=table.getCellRect(patchViewRow,2,true);
        String patchTooltip=table.getToolTipText(new MouseEvent(table,MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(),0,patchCell.x+2,patchCell.y+2,0,false));
        check(patchTooltip.contains("Patch 来源确认")&&patchTooltip.contains("当前授权入口"),
                "a Patch-only result explains its limited scope");
        if (args.length == 1) {
            // A real displayed JTable installs its header from addNotify(). This
            // offscreen preview has no peer, so attach that same header explicitly.
            ((JScrollPane) table.getParent().getParent()).setColumnHeaderView(table.getTableHeader());
            panel.setSize(1120, 720); layout(panel);
            BufferedImage image = new BufferedImage(1120, 720, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            try { panel.printAll(graphics); } finally { graphics.dispose(); }
            ImageIO.write(image, "png", new File(args[0]));
        }
    }

    private static Color color(JTable table, int modelRow, int viewColumn) {
        int viewRow = table.convertRowIndexToView(modelRow);
        Component cell = table.prepareRenderer(table.getCellRenderer(viewRow, viewColumn), viewRow, viewColumn);
        return cell.getBackground();
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) if (child instanceof Container) layout((Container) child);
    }
}
