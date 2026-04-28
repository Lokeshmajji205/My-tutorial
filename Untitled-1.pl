#!/usr/bin/perl
use strict;
use warnings;

foreach my $file (@ARGV) {
    if (-f $file) {
        print "$file is a regular file.\n";
    } elsif (-d $file) {
        print "$file is a directory.\n";
    } else {
        print "$file is a special file (socket, device, pipe, etc).\n";
    }
}