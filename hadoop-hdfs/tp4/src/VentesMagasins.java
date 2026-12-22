package ma.eniad.bigdata;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.util.GenericOptionsParser;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

public class VentesMagasins {
    public static class LireVente
            extends Mapper<LongWritable, Text, Text, Text> {
        @Override
        protected void map(LongWritable position, Text ligne, Context ctx)
                throws IOException, InterruptedException {
            String[] f = ligne.toString().split(";", -1);
            String cle;
            long quantite, montant;
            try {
                if (f.length != 8) throw new IllegalArgumentException();
                LocalDate.parse(f[1]);
                for (int i : new int[]{0, 2, 3, 4}) {
                    if (!f[i].matches("[A-Za-z0-9_-]+")) {
                        throw new IllegalArgumentException();
                    }
                }
                quantite = Long.parseLong(f[5]);
                long prix = Long.parseLong(f[6]);
                if (quantite <= 0 || prix <= 0 ||
                        !(f[7].equals("VALIDEE") || f[7].equals("ANNULEE"))) {
                    throw new IllegalArgumentException();
                }
                montant = Math.multiplyExact(quantite, prix);
                cle = f[2] + "|" + f[3] + "|" + f[4];
            } catch (IllegalArgumentException | ArithmeticException |
                     DateTimeParseException erreur) {
                ctx.getCounter("Ventes", "INVALIDES").increment(1);
                return;
            }
            if (f[7].equals("ANNULEE")) {
                ctx.getCounter("Ventes", "ANNULEES").increment(1);
                return;
            }
            ctx.getCounter("Ventes", "RETENUES").increment(1);
            ctx.write(new Text(cle),
                    new Text("1;" + quantite + ";" + montant));
        }
    }

    public static class TotalMagasin
            extends Reducer<Text, Text, Text, Text> {
        @Override
        protected void reduce(Text cle, Iterable<Text> valeurs, Context ctx)
                throws IOException, InterruptedException {
            long lignes = 0, unites = 0, centimes = 0;
            for (Text valeur : valeurs) {
                String[] v = valeur.toString().split(";");
                lignes = Math.addExact(lignes, Long.parseLong(v[0]));
                unites = Math.addExact(unites, Long.parseLong(v[1]));
                centimes = Math.addExact(centimes, Long.parseLong(v[2]));
            }
            ctx.write(cle, new Text(lignes + ";" + unites + ";" + centimes));
        }
    }

    public static void main(String[] args) throws Exception {
        Configuration conf = new Configuration();
        args = new GenericOptionsParser(conf, args).getRemainingArgs();
        if (args.length != 2) {
            throw new IllegalArgumentException("entree_HDFS sortie_HDFS");
        }
        Job job = Job.getInstance(conf, "TP4 ventes magasins");
        job.setJarByClass(VentesMagasins.class);
        job.setMapperClass(LireVente.class);
        if (conf.getBoolean("tp4.combiner", true)) {
            job.setCombinerClass(TotalMagasin.class);
        }
        job.setReducerClass(TotalMagasin.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(Text.class);
        int reducers = conf.getInt("mapreduce.job.reduces", 2);
        if (reducers < 1) throw new IllegalArgumentException("reducers >= 1");
        job.setNumReduceTasks(reducers);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
