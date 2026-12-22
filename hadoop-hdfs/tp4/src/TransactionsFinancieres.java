package ma.eniad.bigdata;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

public class TransactionsFinancieres {
    public static class LireOperation
            extends Mapper<LongWritable, Text, Text, Text> {
        @Override
        protected void map(LongWritable position, Text ligne, Context ctx)
                throws IOException, InterruptedException {
            String[] f = ligne.toString().split(";", -1);
            String cle;
            long montant;
            try {
                if (f.length != 7) throw new IllegalArgumentException();
                LocalDate.parse(f[1]);
                if (!f[0].matches("[A-Za-z0-9_-]+") ||
                        !f[2].matches("[A-Za-z0-9_-]+") ||
                        !f[3].matches("EUR|USD|MAD") ||
                        !f[4].matches("CREDIT|DEBIT") ||
                        !f[6].matches("EXECUTEE|REJETEE")) {
                    throw new IllegalArgumentException();
                }
                montant = Long.parseLong(f[5]);
                if (montant <= 0) throw new IllegalArgumentException();
                cle = f[1] + "|" + f[2] + "|" + f[3];
            } catch (IllegalArgumentException | DateTimeParseException erreur) {
                ctx.getCounter("Finance", "INVALIDES").increment(1);
                return;
            }
            if (f[6].equals("REJETEE")) {
                ctx.getCounter("Finance", "REJETEES").increment(1);
                return;
            }
            ctx.getCounter("Finance", "RETENUES").increment(1);
            ctx.write(new Text(cle), new Text(f[4] + ";" + montant));
        }
    }

    public static class Bilan
            extends Reducer<Text, Text, Text, Text> {
        @Override
        protected void reduce(Text cle, Iterable<Text> valeurs, Context ctx)
                throws IOException, InterruptedException {
            long nbCredits = 0, nbDebits = 0;
            long credits = 0, debits = 0;
            for (Text valeur : valeurs) {
                String[] v = valeur.toString().split(";");
                long montant = Long.parseLong(v[1]);
                if (v[0].equals("CREDIT")) {
                    nbCredits = Math.addExact(nbCredits, 1);
                    credits = Math.addExact(credits, montant);
                } else {
                    nbDebits = Math.addExact(nbDebits, 1);
                    debits = Math.addExact(debits, montant);
                }
            }
            long net = Math.subtractExact(credits, debits);
            String resultat = nbCredits + ";" + nbDebits + ";" +
                    credits + ";" + debits + ";" + net;
            ctx.write(cle, new Text(resultat));
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("entree_HDFS sortie_HDFS");
        }
        Job job = Job.getInstance(new Configuration(), "TP4 bilan financier");
        job.setJarByClass(TransactionsFinancieres.class);
        job.setMapperClass(LireOperation.class);
        job.setReducerClass(Bilan.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(Text.class);
        job.setNumReduceTasks(2);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
