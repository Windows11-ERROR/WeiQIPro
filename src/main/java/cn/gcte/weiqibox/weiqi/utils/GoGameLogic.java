package cn.gcte.weiqibox.weiqi.utils;

import cn.gcte.weiqibox.weiqi.struct.Position;
import javafx.scene.media.AudioClip;

import java.net.URL;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Queue;

public class GoGameLogic {



    public static class MoveResult {
        public boolean legal;
        public HashSet<Position> capturedStones;
        public Position koPoint;

        public MoveResult(boolean legal, HashSet<Position> capturedStones, Position koPoint) {
            this.legal = legal;
            this.capturedStones = capturedStones;
            this.koPoint = koPoint;
        }
    }

    public static class TerritoryResult {
        public HashSet<Position> blackTerritory;
        public HashSet<Position> whiteTerritory;
        public HashSet<Position> neutral;

        public TerritoryResult(HashSet<Position> bt, HashSet<Position> wt, HashSet<Position> n) {
            this.blackTerritory = bt;
            this.whiteTerritory = wt;
            this.neutral = n;
        }
    }


    public static HashSet<Position> getGroup(int[][] board, int x, int y) {
        HashSet<Position> group = new HashSet<>();
        if (x < 0 || x >= 19 || y < 0 || y >= 19) {
            return group;
        }
        if (board[y][x] == 0) {
            return group;
        }

        int whichColor = board[y][x];
        Queue<Position> queue = new LinkedList<>();
        queue.offer(new Position(x, y));
        group.add(new Position(x, y));

        while (queue.size() > 0) {
            Position cur = queue.poll();
            int[] dx = {-1, 1, 0, 0};
            int[] dy = {0, 0, -1, 1};
            for (int i = 0; i < 4; i++) {
                int nx = cur.x() + dx[i];
                int ny = cur.y() + dy[i];
                if (nx >= 0 && nx < 19 && ny >= 0 && ny < 19) {
                    Position np = new Position(nx, ny);
                    if (board[ny][nx] == whichColor && !group.contains(np)) {
                        group.add(np);
                        queue.offer(np);
                    }
                }
            }
        }
        return group;
    }

    public static HashSet<Position> getCounts(int[][] board, int x, int y) {
        HashSet<Position> counts = new HashSet<>();
        HashSet<Position> group = getGroup(board, x, y);
        int[] dx = {-1, 1, 0, 0};
        int[] dy = {0, 0, -1, 1};
        for (Position stone : group) {
            for (int i = 0; i < 4; i++) {
                int nx = stone.x() + dx[i];
                int ny = stone.y() + dy[i];
                if (nx >= 0 && nx < 19 && ny >= 0 && ny < 19 && board[ny][nx] == 0) {
                    counts.add(new Position(nx, ny));
                }
            }
        }
        return counts;
    }

    public static int countLiberties(int[][] board, int x, int y) {
        return getCounts(board, x, y).size();
    }

    // ============ 落子逻辑 ============

    public static MoveResult tryPlaceStone(int[][] board, int x, int y,
                                           int player, Position koPoint) {
        if (x < 0 || x >= 19 || y < 0 || y >= 19) {
            return new MoveResult(false, new HashSet<>(), null);
        }
        if (board[y][x] != 0) {
            return new MoveResult(false, new HashSet<>(), null);
        }
        if (koPoint != null && x == koPoint.x() && y == koPoint.y()) {
            return new MoveResult(false, new HashSet<>(), null);
        }

        int otherPlayer;
        if (player == 1) {
            otherPlayer = 2;
        } else {
            otherPlayer = 1;
        }

        // 先落子
        board[y][x] = player;

        // 检查对方棋子有没有没气的，没有就提掉
        HashSet<Position> eatDeadStones = new HashSet<>();
        int[] dx = {-1, 1, 0, 0};
        int[] dy = {0, 0, -1, 1};
        for (int i = 0; i < 4; i++) {
            int nx = x + dx[i];
            int ny = y + dy[i];
            if (nx >= 0 && nx < 19 && ny >= 0 && ny < 19) {
                if (board[ny][nx] == otherPlayer) {
                    if (countLiberties(board, nx, ny) == 0) {
                        HashSet<Position> deadStonesGroup = getGroup(board, nx, ny);
                        for (Position p : deadStonesGroup) {
                            eatDeadStones.add(p);
                        }
                    }
                }
            }
        }

        // 提掉对方棋子
        for (Position p : eatDeadStones) {
            board[p.y()][p.x()] = 0;
            new GoGameLogic().playDeadStonesWav();


        }

        // 自杀检测
        if (countLiberties(board, x, y) == 0) {
            board[y][x] = 0;
            for (Position p : eatDeadStones) {
                board[p.y()][p.x()] = otherPlayer;
            }
            return new MoveResult(false, new HashSet<>(), null);
        }

        // 打劫检测：提了1个子 + 自己就1个子
        Position newKo = null;
        if (eatDeadStones.size() == 1) {
            HashSet<Position> myGroup = getGroup(board, x, y);
            if (myGroup.size() == 1) {
                for (Position p : eatDeadStones) {
                    newKo = p;
                    break;
                }
            }
        }

        return new MoveResult(true, eatDeadStones, newKo);
    }

    public void playDeadStonesWav() {
        URL soundUrl = getClass().getResource("/wav/deadStoneMore.wav");
        if (soundUrl == null) {
            System.err.println("音效文件未找到，请将 deadStoneMore.wav 放到 resources 目录下！");
            return;
        }
        AudioClip deadStoneMoreSound = new AudioClip(soundUrl.toString());
            deadStoneMoreSound.play();
    }



}
