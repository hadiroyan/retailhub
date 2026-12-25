#!/bin/sh
# Nginx only reads a renewed certificate after a reload
(while sleep 6h; do nginx -s reload; done) &
