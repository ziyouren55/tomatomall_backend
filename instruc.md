重载nginx
sudo nginx -t && sudo systemctl reload nginx

看实时日志
journalctl -u tomatomall -f
docker compose logs -f

重启后端
sudo systemctl restart tomatomall
