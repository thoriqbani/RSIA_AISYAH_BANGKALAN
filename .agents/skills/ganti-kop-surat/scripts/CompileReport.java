import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.design.JRCompiler;

public class CompileReport {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java CompileReport <source.jrxml> <dest.jasper>");
            System.exit(1);
        }
        try {
            DefaultJasperReportsContext ctx = DefaultJasperReportsContext.getInstance();
            ctx.setProperty(JRCompiler.COMPILER_PREFIX + "java", "net.sf.jasperreports.engine.design.JRJavacCompiler");
            System.setProperty(JRCompiler.COMPILER_PREFIX + "java", "net.sf.jasperreports.engine.design.JRJavacCompiler");
            System.out.println("Compiling " + args[0] + " to " + args[1] + "...");
            JasperCompileManager.compileReportToFile(args[0], args[1]);
            System.out.println("SUCCESS");
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
