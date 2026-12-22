package ma.eniad.bigdata;

import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

public class WordCountTP4 {
    public static class Mots
            extends Mapper<LongWritable, Text, Text, LongWritable> {
        private static final Pattern MOT =
                Pattern.compile("[\\p{L}\\p{N}_]+");
        private static final LongWritable UN = new LongWritable(1);
        private final Text mot = new Text();

        @Override
        protected void map(LongWritable position, Text ligne, Context ctx)
                throws IOException, InterruptedException {
            Matcher lecteur = MOT.matcher(
                    ligne.toString().toLowerCase(Locale.ROOT));
            while (lecteur.find()) {
                mot.set(lecteur.group());
                ctx.write(mot, UN);
            }
        }
    }

    public static class Somme
            extends Reducer<Text, LongWritable, Text, LongWritable> {
        @Override
        protected void reduce(Text mot, Iterable<LongWritable> valeurs,
                              Context ctx)
                throws IOException, InterruptedException {
            long total = 0;
            for (LongWritable valeur : valeurs) {
                total = Math.addExact(total, valeur.get());
            }
            ctx.write(mot, new LongWritable(total));
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("entree_HDFS sortie_HDFS");
        }
        Job job = Job.getInstance(new Configuration(), "TP4 WordCount Java");
        job.setJarByClass(WordCountTP4.class);
        job.setMapperClass(Mots.class);
        job.setCombinerClass(Somme.class);
        job.setReducerClass(Somme.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(LongWritable.class);
        job.setNumReduceTasks(2);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
