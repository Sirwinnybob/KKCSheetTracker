WITH ActiveMaterials AS (
    SELECT ID, Name, MaterialTypeID, ParentID
    FROM Material
    WHERE Deleted = 0 AND Name NOT LIKE '{d}%'
)
SELECT
    JSON_QUERY((
        SELECT m.ID AS id, m.Name AS name, m.MaterialTypeID AS typeId, mt.Name AS type,
               m.ParentID AS parentMaterialId,
               JSON_QUERY((
                   SELECT l.ID AS id, l.Name AS name, l.LayerTypeID AS typeId,
                          l.ParentID AS parentLayerId, l.TextureID AS textureId,
                          l.TextureMapID AS textureMapId, l.FinishID AS finishId,
                          f.Name AS finishName, f.Color AS finishColorCv, l.FinishTypeID AS finishTypeId
                   FROM Layer l LEFT JOIN Finish f ON f.ID = l.FinishID
                   WHERE l.MaterialID = m.ID
                   ORDER BY l.ID FOR JSON PATH
               )) AS layers
        FROM ActiveMaterials m LEFT JOIN refMaterialType mt ON mt.ID = m.MaterialTypeID
        ORDER BY m.ID FOR JSON PATH
    )) AS materials,
    JSON_QUERY((
        SELECT t.ID AS id, t.Name AS name, t.Path AS sourcePath, t.WorldWidth AS worldWidthMm,
               t.WorldHeight AS worldHeightMm, t.Tile AS tile, t.Decal AS decal
        FROM Texture t
        WHERE EXISTS (
            SELECT 1 FROM Layer l JOIN ActiveMaterials m ON m.ID = l.MaterialID
            WHERE l.TextureID = t.ID
        )
        ORDER BY t.ID FOR JSON PATH
    )) AS textures,
    JSON_QUERY((
        SELECT ID AS id, ParentID AS parentId, Name AS name, Flag AS flag
        FROM MaterialMenuTree WHERE MenuID = 1
        ORDER BY Ordinal, ID FOR JSON PATH
    )) AS folders,
    JSON_QUERY((
        SELECT i.MaterialID AS materialId, i.MenuTreeID AS folderId
        FROM MaterialMenuTreeItem i
        JOIN MaterialMenuTree f ON f.ID = i.MenuTreeID AND f.MenuID = 1
        ORDER BY f.Ordinal, i.MenuTreeID, i.MaterialID FOR JSON PATH
    )) AS folderItems
FOR JSON PATH, WITHOUT_ARRAY_WRAPPER;
