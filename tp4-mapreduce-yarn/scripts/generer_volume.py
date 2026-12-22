#!/usr/bin/env python3
"""Données SYNTHETIQUES : réplication contrôlée des cas du TP, identifiants uniques."""
import argparse
from pathlib import Path
from contextlib import ExitStack
import json

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cycles',type=int,default=100000)
    parser.add_argument('--parties',type=int,default=4)
    parser.add_argument('--sortie',type=Path,required=True)
    args=parser.parse_args()
    if args.cycles<1 or args.parties<1 or args.parties>args.cycles:
        parser.error('Il faut cycles >= parties >= 1.')
    root=Path(__file__).resolve().parents[1]
    args.sortie.mkdir(parents=True,exist_ok=False)
    stats={'nature':'synthetique','cycles':args.cycles,'parties':args.parties,'fichiers':[]}
    for name,prefix in [('ventes','V'),('transactions','T'),('wordcount','')]:
        folder=args.sortie/name;folder.mkdir()
        source=root/'donnees'/({'wordcount':'texte.txt'}.get(name,name+'.csv'))
        lines=source.read_text().splitlines()
        with ExitStack() as stack:
            paths=[folder/f'part-{i:03d}.txt' for i in range(args.parties)]
            files=[stack.enter_context(p.open('w',encoding='utf-8',newline='\n')) for p in paths]
            for cycle in range(args.cycles):
                f=files[cycle%args.parties]
                for j,line in enumerate(lines):
                    if prefix:
                        _,tail=line.split(';',1)
                        line=f'{prefix}{cycle*len(lines)+j+1:012d};{tail}'
                    f.write(line+'\n')
        stats['fichiers'] += [{'chemin':str(p.relative_to(args.sortie)),'octets':p.stat().st_size} for p in paths]
    expected=args.sortie/'attendus';expected.mkdir()
    for source in (root/'attendus/validation').glob('*.tsv'):
        if source.stem=='variantes-java':continue
        with (expected/source.name).open('w') as f:
            for line in source.read_text().splitlines():
                key,value=line.split('\t')
                f.write(key+'\t'+';'.join(str(int(n)*args.cycles) for n in value.split(';'))+'\n')
    stats['compteurs']={
        'wordcount':{'Map input records':3*args.cycles,'Map output records':8*args.cycles,'Reduce input groups':4},
        'ventes':{'Map input records':11*args.cycles,'RETENUES':9*args.cycles,'ANNULEES':args.cycles,'INVALIDES':args.cycles,'Reduce input groups':5},
        'transactions':{'Map input records':12*args.cycles,'RETENUES':10*args.cycles,'REJETEES':args.cycles,'INVALIDES':args.cycles,'Reduce input groups':5}}
    (args.sortie/'description.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(stats['compteurs'],ensure_ascii=False,indent=2))
if __name__=='__main__':main()
